package com.example.demo.model.service;

import java.util.Collection;
import java.util.List;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import com.example.demo.model.domain.Enrollment;
import com.example.demo.model.domain.Member;
import com.example.demo.model.domain.Post;
import com.example.demo.model.dto.Notification;
import com.example.demo.model.dto.SeatMessage;
import com.example.demo.model.repository.EnrollmentRepository;
import com.example.demo.model.repository.PostRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class EnrollmentService {
    private final EnrollmentRepository enrollments;
    private final PostRepository posts;
    private final MemberService members;
    private final ApplicationEventPublisher events;

    public void checkOpen(Post post) {
        if (!post.isRecruit()) throw new IllegalArgumentException("모집글만 신청할 수 있습니다.");
        if (post.isFull()) throw new IllegalArgumentException("정원이 마감되었습니다: " + post.getTitle());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public int confirm(Collection<Long> postIds, String username) {
        if (postIds.isEmpty()) throw new IllegalArgumentException("바구니가 비어 있습니다.");
        Member member = members.findByUsername(username);
        // 여러 바구니가 같은 글을 포함해도 항상 같은 순서로 잠근다.
        List<Long> orderedIds = postIds.stream().distinct().sorted().toList();
        for (Long id : orderedIds) {
            Post post = posts.findLockedById(id)
                    .orElseThrow(() -> new IllegalArgumentException("삭제된 모집글이 있습니다."));
            if (enrollments.existsByPostAndMember(post, member)) {
                throw new IllegalArgumentException("이미 신청한 모집글입니다: " + post.getTitle());
            }
            checkOpen(post);
            try {
                enrollments.save(new Enrollment(post, member));
            } catch (DataIntegrityViolationException e) {
                if (e.getCause() instanceof ConstraintViolationException violation
                        && violation.getKind() == ConstraintViolationException.ConstraintKind.UNIQUE) {
                    throw new IllegalArgumentException("이미 신청한 모집글입니다: " + post.getTitle(), e);
                }
                throw e;
            }
            post.setAppliedCount(post.getAppliedCount() + 1);
            publishChange(post, member, "에 신청했습니다. (" + post.getAppliedCount() + "/" + post.getCapacity() + ")");
        }
        return orderedIds.size();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancel(Long enrollmentId, String username) {
        Post post = posts.lockForCancellation(enrollmentId)
                .orElseThrow(() -> new IllegalArgumentException("신청 내역이 없습니다."));
        Enrollment enrollment = enrollments.findById(enrollmentId)
                .orElseThrow(() -> new IllegalArgumentException("신청 내역이 없습니다."));
        Member member = enrollment.getMember();
        if (!member.getUsername().equals(username)) {
            throw new AccessDeniedException("본인의 신청만 취소할 수 있습니다.");
        }
        enrollments.delete(enrollment);
        post.setAppliedCount(post.getAppliedCount() - 1);
        publishChange(post, member, " 신청을 취소했습니다.");
    }

    private void publishChange(Post post, Member member, String action) {
        events.publishEvent(SeatMessage.from(post));
        String writer = post.getAuthor().getUsername();
        if (!writer.equals(member.getUsername())) {
            events.publishEvent(new Notification(writer,
                    member.getName() + "님이 '" + post.getTitle() + "'" + action, post.getId()));
        }
    }
}
