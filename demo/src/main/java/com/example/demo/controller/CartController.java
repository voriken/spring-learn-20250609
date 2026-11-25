package com.example.demo.controller;

import java.security.Principal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.WebUtils;
import com.example.demo.model.domain.Post;
import com.example.demo.model.repository.EnrollmentRepository;
import com.example.demo.model.repository.PostRepository;
import com.example.demo.model.service.EnrollmentService;
import com.example.demo.model.service.PostService;
import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/cart")
@RequiredArgsConstructor
public class CartController {
    private final PostService postService;
    private final PostRepository posts;
    private final EnrollmentService service;
    private final EnrollmentRepository enrollments;

    @SuppressWarnings("unchecked")
    private Set<Long> cart(HttpSession session) {
        synchronized (WebUtils.getSessionMutex(session)) {
            Set<Long> cart = (Set<Long>) session.getAttribute("cart");
            if (cart == null) {
                cart = new CopyOnWriteArraySet<>();
                session.setAttribute("cart", cart);
            }
            return cart;
        }
    }

    @GetMapping
    public String view(HttpSession session, Principal principal, Model model) {
        Set<Long> cart = cart(session);
        Set<Long> missing = new HashSet<>(cart);
        List<Post> cartPosts = posts.findAllById(missing);
        cartPosts.forEach(post -> missing.remove(post.getId()));
        cart.removeAll(missing);
        model.addAttribute("cartPosts", cartPosts);
        model.addAttribute("enrollments", enrollments.findByMember_UsernameOrderByIdDesc(principal.getName()));
        return "cart";
    }

    @PostMapping("/{id}")
    public String add(@PathVariable Long id, HttpSession session, RedirectAttributes redirect) {
        try {
            service.checkOpen(postService.findById(id));
            cart(session).add(id);
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/cart";
    }

    @PostMapping("/{id}/remove")
    public String remove(@PathVariable Long id, HttpSession session) {
        cart(session).remove(id);
        return "redirect:/cart";
    }

    @PostMapping("/confirm")
    public String confirm(HttpSession session, Principal principal, RedirectAttributes redirect) {
        Set<Long> cart = cart(session);
        List<Long> selected = List.copyOf(cart);
        try {
            service.confirm(selected, principal.getName());
            cart.removeAll(selected);
            redirect.addFlashAttribute("message", "신청을 확정했습니다.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/cart";
    }

    @PostMapping("/enrollments/{id}/cancel")
    public String cancel(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        try {
            service.cancel(id, principal.getName());
            redirect.addFlashAttribute("message", "신청을 취소했습니다.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/cart";
    }
}
