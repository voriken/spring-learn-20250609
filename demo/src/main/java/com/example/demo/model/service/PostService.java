package com.example.demo.model.service;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.example.demo.model.domain.Member;
import com.example.demo.model.domain.Post;
import com.example.demo.model.dto.PostForm;
import com.example.demo.model.repository.MemberRepository;
import com.example.demo.model.repository.PostRepository;

@Service // 게시판 서비스
public class PostService {
    @Autowired
    private PostRepository postRepository;
    @Autowired
    private MemberRepository memberRepository;

    public List<Post> findAll() { // 전체 목록 (최신 글이 위로)
        return postRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    public List<Post> findMine(String username) { // [연습문제 ②] 로그인한 사람의 글만 (최신 글이 위로)
        return postRepository.findByAuthor_UsernameOrderByIdDesc(username);
    }

    public Post write(PostForm form, String username) { // 글쓰기 (작성자 = 로그인한 회원)
        validate(form);
        if (form.getCapacity() != null && form.getCapacity() < 1) {
            throw new IllegalArgumentException("모집 정원은 1명 이상이어야 합니다.");
        }
        Member author = memberRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("회원이 존재하지 않습니다."));
        Post post = new Post();
        post.setTitle(form.getTitle().trim());
        post.setContent(form.getContent());
        post.setAuthor(author); // 작성자는 화면이 아니라 서버가 정한다
        post.setCapacity(form.getCapacity());
        post.setCreatedAt(LocalDateTime.now());
        return postRepository.save(post); // INSERT
    }

    public static final int PAGE_SIZE = 10; // 한 페이지에 보여줄 글 수

    // [10주차] 단계 1·2 : 페이지 목록 + 검색 (page 는 0 부터, 검색어가 없으면 전체)
    public Page<Post> findPage(String keyword, int page) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id"));
        if (keyword == null || keyword.isBlank()) { // 앞이 true 면 뒤를 실행하지 않음
            return postRepository.findAll(pageable); // SELECT ... ORDER BY id DESC LIMIT 10 OFFSET page*10
        }
        return postRepository.search(keyword.trim(), pageable); // 검색 결과도 10개씩
    }

    public Post findById(Long id) { // 글 1개 (없으면 404 → templates/error/404.html)
        return postRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "글이 존재하지 않습니다."));
    }

    private Post lockPost(Long id) {
        return postRepository.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "글이 존재하지 않습니다."));
    }

    @Transactional
    public Post read(Long id) { // [연습문제 ①] 상세 보기 : 열 때마다 조회수 1 증가
        Post post = lockPost(id);
        post.setViewCount(post.getViewCount() + 1);
        return post;
    }

    public Post findForEdit(Long id) { // 수정 화면에 보여줄 글 (본인 글만)
        Post post = findById(id);
        checkWriter(post); // 로그인한 사람 = 글쓴이 인지 확인
        return post;
    }

    @Transactional
    public Post edit(Long id, PostForm form) {
        Post post = lockPost(id);
        checkWriter(post);
        validate(form);
        post.setTitle(form.getTitle().trim());
        post.setContent(form.getContent());
        post.setUpdatedAt(LocalDateTime.now()); // 수정 시간 기록
        return post;
    }

    @Transactional
    public void delete(Long id) { // 글 삭제 (본인 또는 관리자)
        Post post = lockPost(id);
        if (!isAdmin()) checkWriter(post); // 관리자는 누구 글이든 삭제 가능
        if (post.getAppliedCount() > 0) throw new IllegalStateException("신청자가 있는 모집글은 삭제할 수 없습니다.");
        postRepository.delete(post); // DELETE
    }

    private void validate(PostForm form) { // 빈 값 검사 (5주차 회원가입과 같은 방식)
        if (form.getTitle() == null || form.getTitle().isBlank()
                || form.getContent() == null || form.getContent().isBlank()) {
            throw new IllegalArgumentException("제목과 내용을 모두 입력하세요.");
        }
        if (form.getTitle().trim().length() > 100) {
            throw new IllegalArgumentException("제목은 100자까지 입력할 수 있습니다.");
        }
    }

    private void checkWriter(Post post) { // 로그인한 사람이 글쓴이인지 → 아니면 403
        String loginUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        if (!post.getAuthor().getUsername().equals(loginUsername)) {
            throw new AccessDeniedException("본인이 쓴 글만 수정·삭제할 수 있습니다.");
        }
    }

    private boolean isAdmin() { // 로그인한 사람이 관리자(ROLE_ADMIN)인지
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }
}
