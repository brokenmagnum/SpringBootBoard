package com.board.question;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.board.answer.Answer;
import com.board.answer.AnswerRepository;
import com.board.user.SiteUser;
import com.board.user.UserRepository;

/**
 * Spring Security 필터와 Thymeleaf 화면, 실제 H2/JPA 쿼리를 함께 실행하는 웹 회귀 테스트입니다.
 * 목록 페이지 이동, 상세 수정·삭제 버튼, 두 탭 수정 충돌, 기본 목록의 SQL 효율을 검증합니다.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:question-web-regression;DB_CLOSE_DELAY=-1")
class QuestionWebRegressionTest {

    private static final Pattern VERSION_INPUT_PATTERN =
            Pattern.compile("name=\"version\"[^>]*value=\"(\\d+)\"");

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private AnswerRepository answerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SqlRecorder sqlRecorder;

    private MockMvc mockMvc;

    private SiteUser author;

    private SiteUser otherUser;

    @TestConfiguration
    static class SqlInspectionConfig {
        @Bean
        SqlRecorder sqlRecorder() {
            return new SqlRecorder();
        }

        @Bean
        HibernatePropertiesCustomizer hibernatePropertiesCustomizer(SqlRecorder sqlRecorder) {
            return properties -> properties.put("hibernate.session_factory.statement_inspector", sqlRecorder);
        }
    }

    static class SqlRecorder implements StatementInspector {
        private final List<String> statements = new CopyOnWriteArrayList<>();

        @Override
        public String inspect(String sql) {
            statements.add(sql);
            return sql;
        }

        void clear() {
            statements.clear();
        }

        List<String> getStatements() {
            return List.copyOf(statements);
        }
    }

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();
        this.answerRepository.deleteAll();
        this.questionRepository.deleteAll();
        this.userRepository.deleteAll();

        this.author = saveUser("author", "author@example.com");
        this.otherUser = saveUser("other", "other@example.com");
        this.sqlRecorder.clear();
    }

    @Test
    void paginatesWithNumericDataPagePreservesKeywordAndHandlesInvalidPages() throws Exception {
        for (int i = 1; i <= 25; i++) {
            saveQuestion("스프링 질문 " + i, "본문 " + i, this.author, LocalDateTime.of(2026, 12, 1, 10, i));
        }
        saveQuestion("기타 질문", "검색어 미포함", this.otherUser, LocalDateTime.of(2026, 12, 1, 9, 0));

        // 0페이지: 이전 비활성, 다음(1)과 번호 링크(0, 1, 2)가 숫자 data-page로 렌더링되고 검색어가 유지됩니다.
        String firstPageHtml = this.mockMvc.perform(get("/question/list").param("kw", "스프링").param("page", "0"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("스프링 질문 25")))
                .andExpect(content().string(not(containsString("스프링 질문 15"))))
                .andExpect(content().string(containsString("data-page=\"0\"")))
                .andExpect(content().string(containsString("data-page=\"1\"")))
                .andExpect(content().string(containsString("data-page=\"2\"")))
                .andExpect(content().string(not(containsString("data-page=\"?page="))))
                .andExpect(content().string(containsString("name=\"kw\" value=\"스프링\"")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(firstPageHtml).doesNotContain("기타 질문");

        // 1페이지(중간 페이지): 이전(0)과 다음(2) 이동이 모두 활성화되고 검색어가 유지됩니다.
        String middlePageHtml = this.mockMvc.perform(get("/question/list").param("kw", "스프링").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("스프링 질문 15")))
                .andExpect(content().string(containsString("스프링 질문 6")))
                .andExpect(content().string(not(containsString("스프링 질문 25"))))
                .andExpect(content().string(not(containsString("스프링 질문 5"))))
                .andExpect(content().string(containsString("data-page=\"0\"")))
                .andExpect(content().string(containsString("data-page=\"2\"")))
                .andExpect(content().string(containsString("name=\"kw\" value=\"스프링\"")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(middlePageHtml).doesNotContain("page-item disabled");

        // 2페이지(마지막 페이지): 이전(1) 이동이 유지되고 남은 5건이 표시됩니다.
        this.mockMvc.perform(get("/question/list").param("kw", "스프링").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("스프링 질문 5")))
                .andExpect(content().string(containsString("스프링 질문 1")))
                .andExpect(content().string(not(containsString("스프링 질문 6"))))
                .andExpect(content().string(containsString("name=\"kw\" value=\"스프링\"")));

        // 음수, 문자열, 오버플로, 빈 값, 범위 초과 페이지 모두 내부 오류 없이 처리됩니다.
        for (String invalidPage : List.of("-1", "abc", "?page=1", "99999999999999", "")) {
            this.mockMvc.perform(get("/question/list").param("page", invalidPage))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("스프링 질문 25")));
        }
        this.mockMvc.perform(get("/question/list").param("page", "999"))
                .andExpect(status().isOk());
    }

    @Test
    void showsEditLinkAndSinglePostDeleteFormOnlyToAuthorAndEnforcesSecurityFilter() throws Exception {
        Question question = saveQuestion("권한 확인 질문", "내용", this.author, LocalDateTime.of(2026, 12, 2, 12, 0));
        Integer id = question.getId();

        // 작성자 화면에는 수정 링크와 POST 삭제 폼 하나만 표시되며 기존 GET 삭제 링크는 없어야 합니다.
        String authorDetailHtml = this.mockMvc.perform(get("/question/detail/{id}", id).with(user("author")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/question/modify/" + id + "\"")))
                .andExpect(content().string(containsString("action=\"/question/delete/" + id + "\"")))
                .andExpect(content().string(not(containsString("data-uri=\"/question/delete/" + id + "\""))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(countOccurrences(authorDetailHtml, "/question/delete/" + id)).isEqualTo(1);

        // 다른 사용자와 비로그인 사용자에게는 수정·삭제 버튼이 표시되지 않습니다.
        this.mockMvc.perform(get("/question/detail/{id}", id).with(user("other")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/question/modify/" + id))))
                .andExpect(content().string(not(containsString("/question/delete/" + id))));
        this.mockMvc.perform(get("/question/detail/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/question/modify/" + id))))
                .andExpect(content().string(not(containsString("/question/delete/" + id))));

        // 비로그인 등록·수정·삭제 요청은 로그인 화면으로 이동합니다.
        this.mockMvc.perform(multipart("/question/create")
                        .param("subject", "비로그인 등록")
                        .param("content", "본문")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/user/login")));
        this.mockMvc.perform(get("/question/modify/{id}", id))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/user/login")));
        this.mockMvc.perform(post("/question/delete/{id}", id).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/user/login")));

        // GET 삭제와 CSRF 누락 POST, 작성자가 아닌 사용자의 변경 요청은 모두 거절됩니다.
        this.mockMvc.perform(multipart("/question/create")
                        .param("subject", "CSRF 누락 등록")
                        .param("content", "본문")
                        .with(user("author")))
                .andExpect(status().isForbidden());
        this.mockMvc.perform(multipart("/question/create")
                        .param("subject", "정상 등록 질문")
                        .param("content", "본문")
                        .with(user("author"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/question/list"));
        assertThat(this.questionRepository.findBySubject("정상 등록 질문")).isNotNull();

        this.mockMvc.perform(get("/question/delete/{id}", id).with(user("author")))
                .andExpect(status().isMethodNotAllowed());
        this.mockMvc.perform(post("/question/delete/{id}", id).with(user("author")))
                .andExpect(status().isForbidden());
        this.mockMvc.perform(multipart("/question/modify/{id}", id)
                        .param("subject", "CSRF 누락")
                        .param("content", "본문")
                        .param("version", "0")
                        .with(user("author")))
                .andExpect(status().isForbidden());
        this.mockMvc.perform(get("/question/modify/{id}", id).with(user("other")))
                .andExpect(status().isForbidden());
        this.mockMvc.perform(multipart("/question/modify/{id}", id)
                        .param("subject", "타인 수정")
                        .param("content", "본문")
                        .param("version", "0")
                        .with(user("other"))
                        .with(csrf()))
                .andExpect(status().isForbidden());
        // 검증 오류가 있는 요청이라도 작성자가 아니면 폼을 다시 보여 주지 않고 거절합니다.
        this.mockMvc.perform(multipart("/question/modify/{id}", id)
                        .param("subject", "")
                        .param("content", "")
                        .param("version", "0")
                        .with(user("other"))
                        .with(csrf()))
                .andExpect(status().isForbidden());
        this.mockMvc.perform(post("/question/delete/{id}", id).with(user("other")).with(csrf()))
                .andExpect(status().isForbidden());
        assertThat(this.questionRepository.findById(id)).isPresent();

        // 작성자가 CSRF 토큰과 함께 POST 삭제를 요청하면 질문이 삭제됩니다.
        this.mockMvc.perform(post("/question/delete/{id}", id).with(user("author")).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
        assertThat(this.questionRepository.findById(id)).isEmpty();
    }

    @Test
    void detectsConflictWhenSavingFromStaleEditTabAndPreservesEarlierSave() throws Exception {
        Question question = saveQuestion("원래 제목", "원래 내용", this.author, LocalDateTime.of(2026, 12, 2, 13, 0));
        Integer id = question.getId();

        // 두 탭이 같은 버전(0)으로 수정 화면을 엽니다.
        String firstTabVersion = extractVersion(this.mockMvc.perform(get("/question/modify/{id}", id)
                        .with(user("author")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
        String secondTabVersion = extractVersion(this.mockMvc.perform(get("/question/modify/{id}", id)
                        .with(user("author")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
        assertThat(firstTabVersion).isEqualTo("0");
        assertThat(secondTabVersion).isEqualTo("0");

        // 첫 번째 탭이 먼저 저장합니다.
        this.mockMvc.perform(multipart("/question/modify/{id}", id)
                        .param("subject", "첫 번째 탭 제목")
                        .param("content", "첫 번째 탭 내용")
                        .param("version", firstTabVersion)
                        .with(user("author"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/question/detail/" + id));

        // 두 번째 탭이 이전 버전으로 저장하면 충돌을 안내하고 앞선 편집 내용을 보존합니다.
        String conflictHtml = this.mockMvc.perform(multipart("/question/modify/{id}", id)
                        .param("subject", "두 번째 탭 덮어쓰기")
                        .param("content", "덮어쓰기 내용")
                        .param("version", secondTabVersion)
                        .with(user("author"))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("다른 화면에서 질문이 먼저 수정됐습니다.")))
                .andExpect(content().string(containsString("최신 내용 다시 불러오기")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        // 충돌 응답의 숨은 버전은 이전 값(0)을 유지해 새로고침 없이 다시 저장해도 덮어쓰기를 막습니다.
        String retryVersion = extractVersion(conflictHtml);
        assertThat(retryVersion).isEqualTo("0");
        this.mockMvc.perform(multipart("/question/modify/{id}", id)
                        .param("subject", "두 번째 탭 재시도")
                        .param("content", "재시도 내용")
                        .param("version", retryVersion)
                        .with(user("author"))
                        .with(csrf()))
                .andExpect(status().isConflict());

        Question preserved = this.questionRepository.findById(id).orElseThrow();
        assertThat(preserved.getSubject()).isEqualTo("첫 번째 탭 제목");
        assertThat(preserved.getContent()).isEqualTo("첫 번째 탭 내용");
        assertThat(preserved.getVersion()).isEqualTo(1L);

        // 최신 버전을 다시 불러와 저장하면 정상 반영됩니다.
        String latestVersion = extractVersion(this.mockMvc.perform(get("/question/modify/{id}", id)
                        .with(user("author")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
        assertThat(latestVersion).isEqualTo("1");

        this.mockMvc.perform(multipart("/question/modify/{id}", id)
                        .param("subject", "병합된 최종 제목")
                        .param("content", "병합된 최종 내용")
                        .param("version", latestVersion)
                        .with(user("author"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/question/detail/" + id));

        Question updated = this.questionRepository.findById(id).orElseThrow();
        assertThat(updated.getSubject()).isEqualTo("병합된 최종 제목");
        assertThat(updated.getVersion()).isEqualTo(2L);
    }

    @Test
    void avoidsSearchJoinsAndPerQuestionAnswerQueriesOnDefaultList() throws Exception {
        for (int i = 1; i <= 12; i++) {
            SiteUser writer = i % 2 == 0 ? this.author : this.otherUser;
            Question question = saveQuestion("목록 질문 " + i, "본문 " + i, writer, LocalDateTime.of(2026, 12, 3, 9, i));
            for (int j = 0; j < i % 4; j++) {
                String answerText = (i == 11 && j == 0) ? "답변키워드 본문" : "답변 " + j;
                saveAnswer(question, answerText, this.author);
            }
        }
        this.sqlRecorder.clear();

        String html = this.mockMvc.perform(get("/question/list"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("목록 질문 12")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        List<String> normalizedQueries = this.sqlRecorder.getStatements().stream()
                .map(sql -> sql.toLowerCase(Locale.ROOT))
                .toList();

        // 기본 목록(12건 중 10건 조회)은 목록 조회 1회 + 전체 건수 조회 1회 + 답변 개수 일괄 집계 1회, 총 3회만 실행됩니다.
        assertThat(normalizedQueries).hasSize(3);
        assertThat(normalizedQueries)
                .noneSatisfy(sql -> assertThat(sql).contains("distinct"))
                .noneSatisfy(sql -> assertThat(sql).contains("from question").contains("join answer"));

        // 답변 개수는 질문마다 따로 조회하지 않고 group by 집계 쿼리 한 번으로 조회합니다.
        List<String> answerQueries = normalizedQueries.stream()
                .filter(sql -> sql.contains("from answer"))
                .toList();
        assertThat(answerQueries).hasSize(1);
        assertThat(answerQueries.getFirst()).contains("group by");

        // 작성자 조회도 질문마다 추가 쿼리가 발생하지 않습니다.
        assertThat(normalizedQueries)
                .noneSatisfy(sql -> assertThat(sql).contains("from site_user"));

        // 답변이 3개(11번), 2개(10번), 1개(9번) 달린 질문에는 답변 개수 배지가 표시되고, 0개(12번)에는 표시되지 않습니다.
        assertThat(html).contains("<span class=\"text-danger small ms-2\">3</span>");
        assertThat(html).contains("<span class=\"text-danger small ms-2\">2</span>");
        assertThat(html).contains("<span class=\"text-danger small ms-2\">1</span>");
        assertThat(html).doesNotContain("<span class=\"text-danger small ms-2\">0</span>");
        assertThat(html).containsPattern("목록 질문 12</a>\\s*</td>");
        assertThat(html).containsPattern("목록 질문 11</a>\\s*<span class=\"text-danger small ms-2\">3</span>");
        assertThat(html).containsPattern("목록 질문 10</a>\\s*<span class=\"text-danger small ms-2\">2</span>");
        assertThat(html).containsPattern("목록 질문 9</a>\\s*<span class=\"text-danger small ms-2\">1</span>");

        // 검색어가 있을 때는 답변 내용 검색이 동작하며, 답변 개수 조회는 여전히 일괄 집계 1회로 유지됩니다.
        this.sqlRecorder.clear();
        this.mockMvc.perform(get("/question/list").param("kw", "답변키워드"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("목록 질문 11")))
                .andExpect(content().string(not(containsString("목록 질문 12"))));
        List<String> searchAnswerCountQueries = this.sqlRecorder.getStatements().stream()
                .map(sql -> sql.toLowerCase(Locale.ROOT))
                .filter(sql -> sql.contains("from answer"))
                .toList();
        assertThat(searchAnswerCountQueries).hasSize(1);
        assertThat(searchAnswerCountQueries.getFirst()).contains("group by");
    }

    private SiteUser saveUser(String username, String email) {
        SiteUser user = new SiteUser();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword("encoded-password");
        return this.userRepository.save(user);
    }

    private Question saveQuestion(String subject, String content, SiteUser writer, LocalDateTime createDate) {
        Question question = new Question();
        question.setSubject(subject);
        question.setContent(content);
        question.setAuthor(writer);
        question.setCreateDate(createDate);
        return this.questionRepository.save(question);
    }

    private void saveAnswer(Question question, String content, SiteUser writer) {
        Answer answer = new Answer();
        answer.setQuestion(question);
        answer.setContent(content);
        answer.setAuthor(writer);
        answer.setCreateDate(LocalDateTime.now());
        this.answerRepository.save(answer);
    }

    private String extractVersion(String html) {
        Matcher matcher = VERSION_INPUT_PATTERN.matcher(html);
        assertThat(matcher.find()).as("수정 폼에 version 숨은 필드가 있어야 합니다.").isTrue();
        return matcher.group(1);
    }

    private int countOccurrences(String text, String token) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(token, index)) != -1) {
            count++;
            index += token.length();
        }
        return count;
    }
}
