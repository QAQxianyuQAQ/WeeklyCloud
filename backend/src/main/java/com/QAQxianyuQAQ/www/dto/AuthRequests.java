package com.QAQxianyuQAQ.www.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthRequests {
    private static final String STUDENT_NO = "^[A-Za-z0-9]{9}$";
    private static final String PASSWORD = "^(?=.*[A-Za-z])(?=.*[0-9]).{8,32}$";

    private AuthRequests() {}

    public record Login(
            @NotBlank @Pattern(regexp = STUDENT_NO, message = "学号必须为 9 位字母或数字") String studentNo,
            @NotBlank @Pattern(regexp = PASSWORD, message = "密码需为 8-32 位且至少包含字母和数字") String password,
            @NotNull Boolean rememberMe
    ) {}

    public record Register(
            @NotBlank @Size(min = 2, max = 30) String name,
            @NotBlank @Pattern(regexp = STUDENT_NO, message = "学号必须为 9 位字母或数字") String studentNo,
            @NotBlank @Pattern(regexp = "^[1-9][0-9]*$", message = "部门编号无效") String departmentId,
            @Email @Size(max = 254) String schoolEmail,
            @NotBlank @Pattern(regexp = PASSWORD, message = "密码需为 8-32 位且至少包含字母和数字") String password
    ) {}

    public record ForgotPassword(
            @NotBlank @Pattern(regexp = STUDENT_NO, message = "学号必须为 9 位字母或数字") String studentNo
    ) {}

    public record ResetPassword(
            @NotBlank @Size(min = 32, max = 512) String token,
            @NotBlank @Pattern(regexp = PASSWORD, message = "密码需为 8-32 位且至少包含字母和数字") String newPassword
    ) {}
}
