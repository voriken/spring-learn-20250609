package com.example.demo;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.example.demo.model.domain.Member;
import com.example.demo.model.dto.PostForm;
import com.example.demo.model.repository.MemberRepository;
import com.example.demo.model.service.PostService;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EnrollmentApiTests {
    @LocalServerPort int port;
    @Autowired MemberRepository members;
    @Autowired PasswordEncoder passwords;
    @Autowired PostService posts;
    @Autowired JdbcTemplate db;
    final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @BeforeAll
    void createMembers() {
        String password = passwords.encode("rush-test");
        for (int i = 1; i <= 30; i++) {
            Member member = new Member();
            member.setUsername("rush" + i);
            member.setName(member.getUsername());
            member.setPassword(password);
            member.setRole("USER");
            members.save(member);
        }
    }

    private long post(Integer capacity) {
        PostForm form = new PostForm();
        form.setTitle("신청 테스트");
        form.setContent("테스트");
        form.setCapacity(capacity);
        return posts.write(form, "rush1").getId();
    }

    private CompletableFuture<HttpResponse<String>> enroll(int user, String ids) {
        URI uri = URI.create("http://127.0.0.1:" + port + "/api/enrollments?postIds=" + ids);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(45));
        if (user != 0) {
            String auth = Base64.getEncoder().encodeToString(("rush" + user + ":rush-test").getBytes(StandardCharsets.UTF_8));
            request.header("Authorization", "Basic " + auth);
        }
        return client.sendAsync(request.POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
    }

    private void burst(int requests, int successes, IntFunction<CompletableFuture<HttpResponse<String>>> send) {
        var pending = IntStream.rangeClosed(1, requests).mapToObj(send).toList();
        List<Integer> statuses = pending.stream().map(f -> f.join().statusCode()).toList();
        assertThat(statuses).allMatch(status -> status == 200 || status == 409);
        assertThat(statuses.stream().filter(status -> status == 200).count()).isEqualTo(successes);
    }

    private void verifySeats(long id, int expected) {
        assertThat(posts.findById(id).getAppliedCount()).isEqualTo(expected);
        for (String aggregate : List.of("count(*)", "count(distinct member_id)")) {
            assertThat(db.queryForObject("select " + aggregate + " from enrollments where post_id = ?", Integer.class, id))
                    .isEqualTo(expected);
        }
    }

    @Test
    void simultaneousRequestsRespectCapacityUniquenessAndLockOrder() {
        for (int capacity : List.of(1, 5)) {
            long id = post(capacity);
            burst(30, capacity, i -> enroll(i, String.valueOf(id)));
            verifySeats(id, capacity);
        }
        long singleUser = post(5);
        burst(5, 1, i -> enroll(1, String.valueOf(singleUser)));
        verifySeats(singleUser, 1);

        long f = post(30), g = post(30);
        burst(30, 30, i -> enroll(i, i % 2 == 0 ? g + "," + f : f + "," + g));
        verifySeats(f, 30);
        verifySeats(g, 30);
    }

    @Test
    void reportsAuthenticationInputAndEnrollmentResults() {
        long id = post(1);
        String ids = String.valueOf(id);
        assertThat(enroll(0, ids).join().statusCode()).isEqualTo(401);
        assertThat(enroll(1, "1,,2").join().statusCode()).isEqualTo(400);
        var success = enroll(1, id + "," + id).join();
        assertThat(success.statusCode()).isEqualTo(200);
        assertThat(success.body()).contains("rush1", "1개 모집글 신청이 확정되었습니다.");
        var duplicate = enroll(1, ids).join();
        assertThat(duplicate.statusCode()).isEqualTo(409);
        assertThat(duplicate.body()).contains("\"error\"", "이미 신청");
        var full = enroll(2, ids).join();
        assertThat(full.statusCode()).isEqualTo(409);
        assertThat(full.body()).contains("정원이 마감");
        var ordinary = enroll(2, String.valueOf(post(null))).join();
        assertThat(ordinary.statusCode()).isEqualTo(409);
        assertThat(ordinary.body()).contains("모집글만 신청");
    }
}
