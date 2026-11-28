package com.ulis.business.controller;

import com.ulis.business.dto.request.ChangePasswordRequest;
import com.ulis.business.dto.request.ForgotPasswordRequest;
import com.ulis.business.dto.request.LoginRequest;
import com.ulis.business.dto.request.OtpVerifyRequest;
import com.ulis.business.dto.request.RefreshTokenRequest;
import com.ulis.business.dto.request.RegisterRequest;
import com.ulis.business.dto.request.ResendOtpRequest;
import com.ulis.business.dto.request.ResetPasswordRequest;
import com.ulis.business.service.AuthService;
import com.ulis.business.service.impl.DevOtpSender;
import com.ulis.core.http.ResponseBuilder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Optional;

/**
 * Auth API — đăng ký + OTP email giáo dục (ticket 02); đăng nhập + refresh JWT (ticket 03).
 */
@RestController
@RequestMapping("/auth")
@Tag(name = "AuthController", description = "Đăng ký, OTP & đăng nhập JWT")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final Optional<DevOtpSender> devOtpSender;

    @GetMapping("/otp/dev-peek")
    @Operation(summary = "Lấy mã OTP vừa sinh trong môi trường dev/local")
    public ResponseEntity<Object> devPeekOtp(@RequestParam String email) {
        String code = devOtpSender.map(s -> s.lastSent(email)).orElse(null);
        return ResponseBuilder.ok(Map.of("email", email, "otpCode", code != null ? code : ""));
    }

    @PostMapping("/register")
    @Operation(summary = "Đăng ký tài khoản (email .edu/.edu.vn) và gửi OTP")
    public ResponseEntity<Object> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseBuilder.ok(null, authService.register(request));
    }

    @PostMapping("/otp/verify")
    @Operation(summary = "Xác minh OTP để kích hoạt tài khoản")
    public ResponseEntity<Object> verifyOtp(@Valid @RequestBody OtpVerifyRequest request) {
        return ResponseBuilder.ok(null, authService.verifyOtp(request));
    }

    @PostMapping("/otp/resend")
    @Operation(summary = "Gửi lại OTP (giới hạn số lần)")
    public ResponseEntity<Object> resendOtp(@Valid @RequestBody ResendOtpRequest request) {
        return ResponseBuilder.ok(null, authService.resendOtp(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Đăng nhập bằng email + mật khẩu, trả cặp JWT")
    public ResponseEntity<Object> login(@Valid @RequestBody LoginRequest request) {
        return ResponseBuilder.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Đổi mới cặp JWT bằng refresh token (xoay vòng)")
    public ResponseEntity<Object> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseBuilder.ok(authService.refresh(request));
    }

    @PostMapping("/password/forgot")
    @Operation(summary = "Gửi OTP đặt lại mật khẩu tới email giáo dục")
    public ResponseEntity<Object> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return ResponseBuilder.ok(null, authService.forgotPassword(request));
    }

    @PostMapping("/password/reset")
    @Operation(summary = "Đặt lại mật khẩu bằng OTP")
    public ResponseEntity<Object> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return ResponseBuilder.ok(null, authService.resetPassword(request));
    }

    @PostMapping("/password/change-otp")
    @Operation(summary = "Gửi OTP xác nhận đổi mật khẩu cho tài khoản đang đăng nhập (user & admin)")
    public ResponseEntity<Object> sendChangePasswordOtp() {
        return ResponseBuilder.ok(null, authService.sendChangePasswordOtp());
    }

    @PostMapping("/password/change")
    @Operation(summary = "Đổi mật khẩu bằng mật khẩu hiện tại và mã OTP (user & admin)")
    public ResponseEntity<Object> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return ResponseBuilder.ok(null, authService.changePassword(request));
    }
}
