package com.remind.auth;

/** Delivers the 4-digit signup code to the address the user typed. */
public interface VerificationMailer {
    void sendSignupCode(String email, String name, String code);

    static String subject() { return "[RE-Mind] 회원가입 인증 코드"; }
    static String body(String name, String code, long minutes) {
        return name + "님, RE-Mind 회원가입을 환영해요.\n\n"
            + "인증 코드: " + code + "\n\n"
            + "앱의 계정 인증 화면에 이 숫자 4자리를 입력해 주세요.\n"
            + "코드는 " + minutes + "분 동안 사용할 수 있어요.\n\n"
            + "본인이 요청하지 않았다면 이 메일을 무시해 주세요.";
    }
}
