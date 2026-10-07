package com.example.demo.controller;

import com.example.demo.model.repository.MemberRepository;

import java.security.Principal;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

import com.example.demo.model.domain.Member;
import com.example.demo.model.domain.TestDB;
import com.example.demo.model.dto.MemberForm;
import com.example.demo.model.service.MemberService;

import com.example.demo.model.service.TestService; // 최상단 서비스 클래스 연동 추가

@Controller
public class MemberController {

    private final MemberRepository memberRepository;

    @GetMapping("/login")
    public String Login() {
        return "login";
    }

    @Autowired
    MemberService memberService; // 클래스 상단에 객체 주입

    MemberController(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    @GetMapping("/signup") // 회원가입 화면
    public String signupForm() {
        return "signup";
    }

    @PostMapping("/signup") // 회원가입 처리
    public String signup(MemberForm memberForm, Model model) {
        try {
            memberService.signup(memberForm);
        } catch (IllegalArgumentException e) { // 중복 아이디 등
            model.addAttribute("error", e.getMessage()); // ${error}
            return "signup"; // 입력값 유지한 채 다시 가입 화면
        }
        return "redirect:/login?signup"; // 성공 → 로그인 화면
    }

    // MemberService : 로그인한 아이디로 회원 조회
    public Member findByUsername(String username) {
        return memberRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException(
                        "회원이 존재하지 않습니다 : " + username));
    }

    // MemberController (import java.security.Principal, Member)
    @GetMapping("/mypage") // 내 정보 : 로그인한 사람만
    public String mypage(Principal principal, Model model) { // 현재 로그인 사용자
        Member member = findByUsername(principal.getName());
        model.addAttribute("member", member);
        return "mypage"; // mypage.html 연결
    }
}
