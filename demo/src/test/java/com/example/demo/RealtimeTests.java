package com.example.demo;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import com.example.demo.model.domain.Member;
import com.example.demo.model.domain.Post;
import com.example.demo.model.dto.Notification;
import com.example.demo.model.dto.PostForm;
import com.example.demo.model.dto.SeatMessage;
import com.example.demo.model.repository.EnrollmentRepository;
import com.example.demo.model.repository.MemberRepository;
import com.example.demo.model.service.CommentService;
import com.example.demo.model.service.EnrollmentService;
import com.example.demo.model.service.PostService;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest
class RealtimeTests {
    @Autowired PostService posts;
    @Autowired CommentService comments;
    @Autowired EnrollmentService service;
    @Autowired EnrollmentRepository enrollments;
    @Autowired MemberRepository members;
    @MockitoSpyBean SimpMessagingTemplate broker;

    @BeforeEach
    void accounts() {
        for (String username : List.of("writer", "reader")) {
            if (members.existsByUsername(username)) continue;
            Member member = new Member();
            member.setUsername(username);
            member.setName(username);
            member.setRole("USER");
            member.setPassword("unused");
            members.save(member);
        }
    }

    private Post recruit(String title) {
        PostForm form = new PostForm();
        form.setTitle(title);
        form.setContent("내용");
        form.setCapacity(1);
        return posts.write(form, "writer");
    }

    @Test
    void rollbackKeepsEarlierSeatAndSendsNothing() {
        Post open = recruit("빈 글");
        Post full = recruit("마감 글");
        service.confirm(List.of(full.getId()), "writer");
        verify(broker, never()).convertAndSendToUser(anyString(), anyString(), any(Notification.class));
        clearInvocations(broker);

        assertThatIllegalArgumentException().isThrownBy(() -> service.confirm(List.of(open.getId(), full.getId()), "reader"));
        assertThat(posts.findById(open.getId()).getRemaining()).isOne();
        assertThat(enrollments.existsByPostAndMember(open, members.findByUsername("reader").orElseThrow())).isFalse();
        verify(broker, never()).convertAndSend(anyString(), any(SeatMessage.class));
        verify(broker, never()).convertAndSendToUser(anyString(), anyString(), any(Notification.class));
    }

    @Test
    void confirmCancelAndCommentNotifyOnlyTheWriterAfterCommit() {
        Long id = recruit("특강").getId();
        service.confirm(List.of(id), "reader");
        Long enrollmentId = enrollments.findByMember_UsernameOrderByIdDesc("reader").getFirst().getId();
        verify(broker).convertAndSend("/topic/seats", new SeatMessage(id, 1, 1, 0));
        verify(broker).convertAndSendToUser("writer", "/queue/notifications",
                new Notification("writer", "reader님이 '특강'에 신청했습니다. (1/1)", id));
        assertThatExceptionOfType(AccessDeniedException.class).isThrownBy(() -> service.cancel(enrollmentId, "writer"));
        assertThat(posts.findById(id).isFull()).isTrue();
        service.cancel(enrollmentId, "reader");
        assertThat(posts.findById(id).getRemaining()).isOne();
        verify(broker).convertAndSend("/topic/seats", new SeatMessage(id, 0, 1, 1));
        verify(broker).convertAndSendToUser("writer", "/queue/notifications",
                new Notification("writer", "reader님이 '특강' 신청을 취소했습니다.", id));

        clearInvocations(broker);
        comments.write(id, "내 댓글", "writer");
        verify(broker, never()).convertAndSendToUser(anyString(), anyString(), any(Notification.class));
        comments.write(id, "신청할게요", "reader");
        verify(broker).convertAndSendToUser("writer", "/queue/notifications",
                new Notification("writer", "reader님이 '특강'에 댓글을 남겼습니다.", id));
    }
}
