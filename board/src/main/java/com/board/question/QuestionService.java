package com.board.question;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.board.DataNotFoundException;
import com.board.answer.Answer;
import com.board.answer.AnswerRepository;
import com.board.user.SiteUser;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;

/**
 * 질문 조회와 검색을 처리하고, 질문의 본문과 첨부파일을 같은 작업 단위에서 변경합니다.
 * 수정과 삭제는 요청한 사용자가 작성자인지 확인한 뒤 진행합니다.
 */
@RequiredArgsConstructor
@Service
public class QuestionService {

    private final QuestionRepository questionRepository;

    private final QuestionAttachmentRepository attachmentRepository;

    private final AnswerRepository answerRepository;

    private static final int MAX_ATTACHMENTS = 3;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "png", "jpg", "jpeg", "txt");

    public List<Question> getList() {
        return this.questionRepository.findAll();
    }

    public Question getQuestion(Integer id) {
        Optional<Question> question = this.questionRepository.findById(id);
        if (question.isPresent()) {
            return question.get();
        } else {
            throw new DataNotFoundException("question not found");
        }
    }

    // public void create(String subject, String content, SiteUser user) {
    // Question q = new Question();
    // q.setSubject(subject);
    // q.setContent(content);
    // q.setCreateDate(LocalDateTime.now());
    // q.setAuthor(user);
    // this.questionRepository.save(q);
    // }

    // 첨부파일 없는 호출도 동일한 등록 경로를 사용합니다. 내부 메서드 호출에 앞서 이 진입점에서 트랜잭션을 시작합니다.
    @Transactional
    public void create(String subject, String content, SiteUser user) {
        create(subject, content, user, List.of());
    }

    /**
     * 지정된 파일을 검증하고 읽은 뒤 질문을 저장합니다. 첨부파일은 질문에 설정된 JPA 연쇄 저장으로 함께 반영됩니다.
     * 파일 읽기를 마친 후 저장하므로 읽기 오류가 발생한 요청에서 질문만 먼저 등록되는 상황을 피합니다.
     */
    @Transactional
    public void create(String subject, String content, SiteUser user, List<MultipartFile> files) {
        List<MultipartFile> uploads = getSelectedFiles(files);
        checkAttachmentCount(uploads.size());

        Question question = new Question();
        question.setSubject(subject);
        question.setContent(content);
        question.setCreateDate(LocalDateTime.now());
        question.setAuthor(user);
        addAttachments(question, uploads);
        this.questionRepository.save(question);
    }

    /**
     * 질문을 최신 등록순으로 정렬해 화면에 열 건씩 전달합니다.
     *
     * @param page 첫 페이지가 0인 페이지 번호
     * @param kw 질문과 답변에서 부분 일치로 찾을 검색어
     * @return 질문 목록과 전체 페이지 수 등 페이지 이동에 필요한 정보
     */
    public Page<Question> getList(int page, String kw) {
        int safePage = Math.max(page, 0);
        List<Sort.Order> sorts = new ArrayList<>();
        sorts.add(Sort.Order.desc("createDate"));
        Pageable pageable = PageRequest.of(safePage, 10, Sort.by(sorts));
        if (!StringUtils.hasText(kw)) {
            return this.questionRepository.findAll(pageable);
        }
        Specification<Question> spec = search(kw.strip());
        return this.questionRepository.findAll(spec, pageable);
    }

    // 목록 화면에서 질문별 answerList를 지연 로딩하지 않도록 현재 페이지의 답변 개수를 한 번에 조회합니다.
    public Map<Integer, Long> getAnswerCounts(List<Question> questions) {
        List<Integer> questionIds = questions.stream()
                .map(Question::getId)
                .filter(Objects::nonNull)
                .toList();
        if (questionIds.isEmpty()) {
            return Map.of();
        }
        return this.answerRepository.countByQuestionIds(questionIds).stream()
                .collect(Collectors.toMap(
                        AnswerRepository.QuestionAnswerCount::getQuestionId,
                        AnswerRepository.QuestionAnswerCount::getAnswerCount));
    }

    // public void modify(Question question, String subject, String content) {
    // question.setSubject(subject);
    // question.setContent(content);
    // question.setModifyDate(LocalDateTime.now());
    // this.questionRepository.save(question);
    // }

    // public void delete(Question question) {
    // this.questionRepository.delete(question);
    // }

    /**
     * 잠금이 걸린 질문을 기준으로 삭제 요청과 새 업로드를 검증한 뒤 제목, 본문, 첨부 목록을 갱신합니다.
     * 조회한 질문은 트랜잭션 안에서 관리되므로, 커밋할 때 JPA가 변경을 감지하고 제거된 첨부파일도 삭제합니다.
     */
    @Transactional
    public void modify(Integer id, QuestionForm form, String username) {
        Question question = getQuestionForUpdate(id, username);
        // 잠금을 획득한 최신 버전과 폼이 열어 둔 버전을 비교해 오래된 수정 화면의 덮어쓰기를 막습니다.
        if (!Objects.equals(form.getVersion(), question.getVersion())) {
            throw new QuestionConflictException("다른 화면에서 질문이 먼저 수정됐습니다. 최신 내용을 확인한 뒤 다시 저장해 주세요.");
        }
        List<QuestionAttachment> attachments = question.getAttachments();
        // 같은 ID가 여러 번 제출돼도 삭제 개수를 한 번만 계산합니다.
        Set<Integer> removalIds = new HashSet<>(form.getRemoveAttachmentIds());
        Set<Integer> existingIds = attachments.stream()
                .map(QuestionAttachment::getId)
                .collect(Collectors.toSet());

        // 다른 요청에서 먼저 삭제한 파일이나 이 질문에 속하지 않는 파일이 들어오면 목록을 다시 확인하도록 안내합니다.
        if (!existingIds.containsAll(removalIds)) {
            throw new AttachmentValidationException("첨부 목록이 변경됐습니다. 목록을 확인하고 다시 저장해 주세요.");
        }

        List<MultipartFile> uploads = getSelectedFiles(form.getFiles());
        // 삭제 예정 파일의 자리를 같은 요청에서 새 파일로 채울 수 있도록 저장 후 남을 개수를 검사합니다.
        checkAttachmentCount(attachments.size() - removalIds.size() + uploads.size());

        attachments.removeIf(attachment -> removalIds.contains(attachment.getId()));
        addAttachments(question, uploads);
        question.setSubject(form.getSubject());
        question.setContent(form.getContent());
        question.setModifyDate(LocalDateTime.now());
        question.increaseVersion();
    }

    // 첨부 목록을 갱신하는 수정과 질문 삭제가 겹칠 수 있어 두 작업에서 같은 질문 행을 잠급니다.
    @Transactional
    public void delete(Integer id, String username) {
        Question question = getQuestionForUpdate(id, username);
        this.questionRepository.delete(question);
    }

    // 수정 화면을 그리거나 유효성 오류를 다시 보여 줄 때는 조회와 작성자 확인만 수행합니다.
    public Question getEditableQuestion(Integer id, String username) {
        Question question = getQuestion(id);
        checkAuthor(question, username);
        return question;
    }

    public List<QuestionAttachmentRepository.Summary> getAttachments(Integer questionId) {
        return this.attachmentRepository.findByQuestion_IdOrderByIdAsc(questionId);
    }

    // 다운로드에 필요한 파일 본문은 첨부파일이 URL의 질문에 속하는지 확인하는 조회에서 가져옵니다.
    @Transactional(readOnly = true)
    public QuestionAttachment getAttachment(Integer questionId, Integer attachmentId) {
        return this.attachmentRepository.findByQuestion_IdAndId(questionId, attachmentId)
                .orElseThrow(() -> new DataNotFoundException("attachment not found"));
    }

    private Question getQuestionForUpdate(Integer id, String username) {
        Question question = this.questionRepository.findForUpdate(id)
                .orElseThrow(() -> new DataNotFoundException("question not found"));
        checkAuthor(question, username);
        return question;
    }

    // 작성자가 없는 질문도 조회할 수 있지만, 작성자 본인을 확인할 수 없는 상태이므로 수정과 삭제를 거절합니다.
    private void checkAuthor(Question question, String username) {
        if (question.getAuthor() == null || !question.getAuthor().getUsername().equals(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "질문 작성자만 변경할 수 있습니다.");
        }
    }

    // 비어 있는 파일 입력 칸은 건너뜁니다. 이름이 있는 0바이트 파일은 선택된 파일로 보고 검증 단계에서 오류를 표시합니다.
    private List<MultipartFile> getSelectedFiles(List<MultipartFile> files) {
        return files.stream()
                .filter(file -> !file.isEmpty() || StringUtils.hasText(file.getOriginalFilename()))
                .toList();
    }

    private void checkAttachmentCount(int count) {
        if (count > MAX_ATTACHMENTS) {
            throw new AttachmentValidationException("질문당 파일은 최대 3개까지 첨부할 수 있습니다.");
        }
    }

    private void addAttachments(Question question, List<MultipartFile> files) {
        for (MultipartFile file : files) {
            if (file.isEmpty()) {
                throw new AttachmentValidationException("내용이 비어 있는 파일은 첨부할 수 없습니다.");
            }

            String originalFilename = file.getOriginalFilename();
            // 클라이언트에서 경로가 포함된 이름을 보내도 경로 구분자를 통일해 마지막 이름만 저장합니다.
            String filename = originalFilename == null
                    ? "" : StringUtils.getFilename(originalFilename.replace('\\', '/')).strip();
            if (filename.isBlank() || filename.length() > 200
                    || filename.codePoints().anyMatch(Character::isISOControl)) {
                throw new AttachmentValidationException("파일 이름을 확인해 주세요. 최대 200자까지 사용할 수 있습니다.");
            }

            int dot = filename.lastIndexOf('.');
            // 서버의 기본 언어 설정과 관계없이 같은 확장자를 허용합니다.
            String extension = dot > 0 ? filename.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
            if (!ALLOWED_EXTENSIONS.contains(extension)) {
                throw new AttachmentValidationException("PDF, PNG, JPG, JPEG, TXT 파일만 첨부할 수 있습니다.");
            }

            try {
                question.addAttachment(filename, file.getBytes());
            } catch (IOException e) {
                // 읽기 실패를 런타임 예외로 전달해 앞서 첨부 목록을 바꾼 경우에도 트랜잭션이 롤백되게 합니다.
                throw new UncheckedIOException("첨부파일을 읽을 수 없습니다.", e);
            }
        }
    }

    /** 수정할 수 있는 첨부 입력 오류를 컨트롤러에서 폼 오류로 표시할 때 사용합니다. */
    public static class AttachmentValidationException extends RuntimeException {
        AttachmentValidationException(String message) {
            super(message);
        }
    }

    /** 수정 화면을 연 뒤 질문이 먼저 변경돼 저장을 중단할 때 사용합니다. */
    public static class QuestionConflictException extends RuntimeException {
        QuestionConflictException(String message) {
            super(message);
        }
    }

    // 추천
    public void vote(Question question, SiteUser siteUser) {
        // 같은 사용자가 다시 추천해도 Set에 같은 사용자가 중복되어 들어가지 않습니다.
        question.getVoter().add(siteUser);
        this.questionRepository.save(question);
    }

    private Specification<Question> search(String kw) {
        return new Specification<>() {
            private static final long serialVersionUID = 1L;

            @Override
            public Predicate toPredicate(Root<Question> q, CriteriaQuery<?> query, CriteriaBuilder cb) {
                // 여러 답변이 일치해도 질문 하나가 페이지에 한 번만 나타나야 합니다.
                query.distinct(true); // 중복을 제거
                // 작성자나 답변이 없는 질문도 제목과 본문으로 검색할 수 있도록 외부 조인을 사용합니다.
                Join<Question, SiteUser> u1 = q.join("author", JoinType.LEFT);
                Join<Question, Answer> a = q.join("answerList", JoinType.LEFT);
                Join<Answer, SiteUser> u2 = a.join("author", JoinType.LEFT);
                return cb.or(cb.like(q.get("subject"), "%" + kw + "%"), // 제목
                        cb.like(q.get("content"), "%" + kw + "%"), // 내용
                        cb.like(u1.get("username"), "%" + kw + "%"), // 질문 작성자
                        cb.like(a.get("content"), "%" + kw + "%"), // 답변 내용
                        cb.like(u2.get("username"), "%" + kw + "%")); // 답변 작성자
            }
        };
    }
}
