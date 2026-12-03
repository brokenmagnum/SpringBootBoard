package com.board.question;

import java.nio.charset.StandardCharsets;
import java.security.Principal;

import org.springframework.data.domain.Page;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.board.CommonUtil;
import com.board.answer.AnswerForm;
import com.board.user.SiteUser;
import com.board.user.UserService;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 질문 화면과 첨부파일 다운로드 요청의 진입점입니다.
 * 폼 검증 오류는 화면에 표시하고, 질문 및 첨부 정보의 변경과 작성자 확인은 서비스에 맡깁니다.
 */
@RequestMapping("/question")
@RequiredArgsConstructor
@Controller
public class QuestionController {

    private final QuestionService questionService;
    private final UserService userService;
    private final CommonUtil commonUtil;

    @GetMapping("/list")
    public String list(Model model, @RequestParam(value = "page", defaultValue = "0") String page,
            @RequestParam(value = "kw", defaultValue = "") String kw) {
        int pageNumber = parsePage(page);
        Page<Question> paging = this.questionService.getList(pageNumber, kw);
        model.addAttribute("paging", paging);
        model.addAttribute("answerCountByQuestionId", this.questionService.getAnswerCounts(paging.getContent()));
        // 페이지가 바뀌어도 같은 조건으로 검색할 수 있도록 검색어를 화면에 돌려줍니다.
        model.addAttribute("kw", kw);
        return "question_list";
    }

    @GetMapping(value = "/detail/{id}")
    public String detail(Model model, @PathVariable("id") Integer id, AnswerForm answerForm) {
        Question question = this.questionService.getQuestion(id);
        model.addAttribute("question", question);
        // 화면은 본문 원문과 별도로 렌더링된 HTML을 사용하고, 답변 HTML은 답변 ID로 찾아 표시합니다.
        model.addAttribute("questionHtml", commonUtil.markdown(question.getContent()));
        model.addAttribute("answerHtmlById", commonUtil.renderAnswerHtmlById(question.getAnswerList()));
        model.addAttribute("attachments", this.questionService.getAttachments(id));
        return "question_detail";
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/create")
    public String questionCreate(QuestionForm questionForm) {
        return "question_form";
    }

    // @PreAuthorize("isAuthenticated()")
    // @PostMapping("/create")
    // public String questionCreate(@Valid QuestionForm questionForm, BindingResult
    // bindingResult, Principal principal) {
    // if (bindingResult.hasErrors()) {
    // return "question_form";
    // }
    // SiteUser siteUser = this.userService.getUser(principal.getName());
    // this.questionService.create(questionForm.getSubject(),
    // questionForm.getContent(), siteUser);
    // return "redirect:/question/list";
    // }

    @PreAuthorize("isAuthenticated()")
    @PostMapping("/create")
    public String questionCreate(@Valid QuestionForm questionForm, BindingResult bindingResult, Principal principal) {
        if (bindingResult.hasErrors()) {
            return "question_form";
        }

        // 폼으로 작성자를 받지 않고 인증된 사용자 이름으로 저장할 작성자를 조회합니다.
        SiteUser siteUser = this.userService.getUser(principal.getName());
        try {
            this.questionService.create(questionForm.getSubject(), questionForm.getContent(),
                    siteUser, questionForm.getFiles());
        } catch (QuestionService.AttachmentValidationException e) {
            // 파일 개수처럼 첨부 목록 전체에 해당하는 오류는 폼 전체 오류로 표시합니다.
            bindingResult.reject("attachment.invalid", e.getMessage());
            return "question_form";
        }
        return "redirect:/question/list";
    }

    // // questionModify 메서드를 추가했다.
    // // 만약 현재 로그인한 사용자와 질문의 작성자가 동일하지 않을 경우에는 '수정 권한이 없습니다.'라는 오류가 발생하도록
    // // ResponseStatusException을 발생시킨다. 만약 동일하다면 questionForm에 기존 질문의 제목과 내용을 세팅하고
    // // question_form.html을 반환한다.
    // @PreAuthorize("isAuthenticated()")
    // @GetMapping("/modify/{id}")
    // public String questionModify(QuestionForm questionForm, @PathVariable("id")
    // Integer id, Principal principal) {
    // Question question = this.questionService.getQuestion(id);
    // if (!question.getAuthor().getUsername().equals(principal.getName())) {
    // throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "수정권한이 없습니다.");
    // }
    // questionForm.setSubject(question.getSubject());
    // questionForm.setContent(question.getContent());
    // return "question_form";
    // }

    // // 수정
    // @PreAuthorize("isAuthenticated()")
    // @PostMapping("/modify/{id}")
    // public String questionModify(@Valid QuestionForm questionForm, BindingResult
    // bindingResult,
    // Principal principal, @PathVariable("id") Integer id) {
    // if (bindingResult.hasErrors()) {
    // return "question_form";
    // }
    // Question question = this.questionService.getQuestion(id);
    // if (!question.getAuthor().getUsername().equals(principal.getName())) {
    // throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "수정권한이 없습니다.");
    // }
    // this.questionService.modify(question, questionForm.getSubject(),
    // questionForm.getContent());
    // return String.format("redirect:/question/detail/%s", id);
    // }

    // // 삭제
    // @PreAuthorize("isAuthenticated()")
    // @GetMapping("/delete/{id}")
    // public String questionDelete(Principal principal, @PathVariable("id") Integer
    // id) {
    // Question question = this.questionService.getQuestion(id);
    // if (!question.getAuthor().getUsername().equals(principal.getName())) {
    // throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "삭제권한이 없습니다.");
    // }
    // this.questionService.delete(question);
    // return "redirect:/";
    // }

    // 작성자인지 확인한 뒤 기존 제목, 본문, 첨부 목록을 수정 화면에 전달합니다.
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/modify/{id}")
    public String questionModify(Model model, QuestionForm questionForm, @PathVariable("id") Integer id,
            Principal principal) {
        Question question = this.questionService.getEditableQuestion(id, principal.getName());
        questionForm.setSubject(question.getSubject());
        questionForm.setContent(question.getContent());
        questionForm.setVersion(question.getVersion());
        addModifyAttributes(model, id);
        return "question_form";
    }

    @PreAuthorize("isAuthenticated()")
    @PostMapping("/modify/{id}")
    public String questionModify(Model model, @Valid QuestionForm questionForm, BindingResult bindingResult,
            Principal principal, @PathVariable("id") Integer id, HttpServletResponse response) {
        if (bindingResult.hasErrors()) {
            // 수정 요청을 처리하지 못한 경우에도 작성자 확인을 마친 뒤 기존 첨부 목록을 화면에 다시 채웁니다.
            this.questionService.getEditableQuestion(id, principal.getName());
            addModifyAttributes(model, id);
            return "question_form";
        }

        try {
            this.questionService.modify(id, questionForm, principal.getName());
        } catch (QuestionService.QuestionConflictException e) {
            bindingResult.reject("question.conflict", e.getMessage());
            model.addAttribute("questionConflict", true);
            addModifyAttributes(model, id);
            response.setStatus(HttpStatus.CONFLICT.value());
            return "question_form";
        } catch (QuestionService.AttachmentValidationException e) {
            bindingResult.reject("attachment.invalid", e.getMessage());
            // 다른 요청이 첨부 목록을 바꿨을 수 있으므로 폼을 다시 그릴 때 현재 목록을 조회합니다.
            addModifyAttributes(model, id);
            return "question_form";
        }
        return "redirect:/question/detail/" + id;
    }

    @PreAuthorize("isAuthenticated()")
    @PostMapping("/delete/{id}")
    public String questionDelete(Principal principal, @PathVariable("id") Integer id) {
        this.questionService.delete(id, principal.getName());
        return "redirect:/";
    }

    /**
     * 첨부파일을 UTF-8 파일명으로 내려보냅니다.
     * 일반 바이너리 유형과 다운로드 헤더를 지정하고, 브라우저가 파일 내용에서 유형을 추측하지 않도록 요청합니다.
     */
    @GetMapping("/{id}/attachments/{attachmentId}")
    public ResponseEntity<byte[]> downloadAttachment(@PathVariable("id") Integer id,
            @PathVariable("attachmentId") Integer attachmentId) {
        QuestionAttachment attachment = this.questionService.getAttachment(id, attachmentId);
        String disposition = ContentDisposition.attachment()
                .filename(attachment.getOriginalFilename(), StandardCharsets.UTF_8)
                .build()
                .toString();

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .header("X-Content-Type-Options", "nosniff")
                .body(attachment.getContent());
    }

    private void addModifyAttributes(Model model, Integer id) {
        model.addAttribute("questionId", id);
        model.addAttribute("attachments", this.questionService.getAttachments(id));
    }

    // 숫자가 아니거나 음수인 페이지 요청은 오류 대신 첫 페이지로 보정합니다.
    private int parsePage(String page) {
        try {
            return Math.max(Integer.parseInt(page.trim()), 0);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // 추천
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/vote/{id}")
    public String questionVote(Principal principal, @PathVariable("id") Integer id) {
        Question question = this.questionService.getQuestion(id);
        SiteUser siteUser = this.userService.getUser(principal.getName());
        this.questionService.vote(question, siteUser);
        return String.format("redirect:/question/detail/%s", id);
    }
}
