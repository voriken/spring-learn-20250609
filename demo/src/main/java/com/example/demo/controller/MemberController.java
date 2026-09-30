package com.example.demo.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

import com.example.demo.model.domain.TestDB;
import com.example.demo.model.dto.MemberForm;
import com.example.demo.model.service.MemberService;

import com.example.demo.model.service.TestService; // 최상단 서비스 클래스 연동 추가

@Controller
public class MemberController {

    @GetMapping("/login")
    public String Login() {
        return "login";
    }

    @Autowired
    MemberService memberService; // 클래스 상단에 객체 주입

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
}
