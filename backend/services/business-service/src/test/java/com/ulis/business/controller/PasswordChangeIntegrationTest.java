package com.ulis.business.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ulis.business.entity.User;
import com.ulis.business.enums.UserRole;
import com.ulis.business.enums.UserStatus;
import com.ulis.business.repository.UserRepository;
import com.ulis.business.service.impl.DevOtpSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test đổi mật khẩu bằng OTP cho tài khoản đang đăng nhập (user & admin).
 */
@SpringBootTest
@AutoConfigureMockMvc
class PasswordChangeIntegrationTest {

    private static final String USER_EMAIL = "change.user@ulis.edu.vn";
    private static final String ADMIN_EMAIL = "change.admin@ulis.edu.vn";
    private static final String OLD_PASSWORD = "Matkhau@123";
    private static final String NEW_PASSWORD = "Matkhaumoi@456";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private DevOtpSender devOtpSender;

    @BeforeEach
    void setUp() {
        devOtpSender.reset();
        userRepository.deleteAll();
    }

    private ResultActions postJson(String url, Object body) throws Exception {
        return mockMvc.perform(post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions authedPost(String url, String token, Object body) throws Exception {
        var req = post(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON);
        if (body != null) {
            req.content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(req);
    }

    private String loginToken(String email, String password) throws Exception {
        MvcResult res = postJson("/auth/login", Map.of("email", email, "password", password))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    private String createActiveAccountAndLogin(String email, UserRole role) throws Exception {
        LocalDateTime now = LocalDateTime.now();
        User user = User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(OLD_PASSWORD))
                .fullName("Test " + role.name())
                .role(role)
                .status(UserStatus.ACTIVE)
                .createdAt(now)
                .createdBy(email)
                .build();
        userRepository.save(user);
        return loginToken(email, OLD_PASSWORD);
    }

    @Test
    @DisplayName("Chưa đăng nhập gọi API đổi mật khẩu / gửi OTP bị từ chối 401")
    void unauthenticatedRequestsRejected() throws Exception {
        mockMvc.perform(post("/auth/password/change-otp"))
                .andExpect(status().isUnauthorized());

        postJson("/auth/password/change",
                Map.of("currentPassword", OLD_PASSWORD, "otpCode", "123456", "newPassword", NEW_PASSWORD))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("User gửi OTP và đổi mật khẩu thành công; mật khẩu cũ hết hiệu lực, OTP dùng 1 lần")
    void studentChangePasswordWithOtpSuccess() throws Exception {
        String token = createActiveAccountAndLogin(USER_EMAIL, UserRole.STUDENT);

        authedPost("/auth/password/change-otp", token, null)
                .andExpect(status().isOk());

        String otp = devOtpSender.lastSent(USER_EMAIL);
        authedPost("/auth/password/change", token,
                Map.of("currentPassword", OLD_PASSWORD, "otpCode", otp, "newPassword", NEW_PASSWORD))
                .andExpect(status().isOk());

        // Mật khẩu cũ không đăng nhập được nữa
        postJson("/auth/login", Map.of("email", USER_EMAIL, "password", OLD_PASSWORD))
                .andExpect(status().isUnauthorized());

        // Mật khẩu mới đăng nhập thành công
        postJson("/auth/login", Map.of("email", USER_EMAIL, "password", NEW_PASSWORD))
                .andExpect(status().isOk());

        // OTP không thể tái sử dụng
        String newToken = loginToken(USER_EMAIL, NEW_PASSWORD);
        authedPost("/auth/password/change", newToken,
                Map.of("currentPassword", NEW_PASSWORD, "otpCode", otp, "newPassword", "Matkhaukhac@789"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Admin gửi OTP và đổi mật khẩu thành công")
    void adminChangePasswordWithOtpSuccess() throws Exception {
        String token = createActiveAccountAndLogin(ADMIN_EMAIL, UserRole.ADMIN);

        authedPost("/auth/password/change-otp", token, null)
                .andExpect(status().isOk());

        String otp = devOtpSender.lastSent(ADMIN_EMAIL);
        authedPost("/auth/password/change", token,
                Map.of("currentPassword", OLD_PASSWORD, "otpCode", otp, "newPassword", NEW_PASSWORD))
                .andExpect(status().isOk());

        postJson("/auth/login", Map.of("email", ADMIN_EMAIL, "password", NEW_PASSWORD))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Sai mật khẩu hiện tại, sai OTP, hoặc mật khẩu mới trùng mật khẩu cũ đều bị từ chối 400")
    void invalidInputsRejected() throws Exception {
        String token = createActiveAccountAndLogin(USER_EMAIL, UserRole.STUDENT);

        authedPost("/auth/password/change-otp", token, null)
                .andExpect(status().isOk());
        String otp = devOtpSender.lastSent(USER_EMAIL);

        // Sai mật khẩu hiện tại
        authedPost("/auth/password/change", token,
                Map.of("currentPassword", "SaiMatKhau@1", "otpCode", otp, "newPassword", NEW_PASSWORD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());

        // Mật khẩu mới trùng mật khẩu cũ
        authedPost("/auth/password/change", token,
                Map.of("currentPassword", OLD_PASSWORD, "otpCode", otp, "newPassword", OLD_PASSWORD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());

        // Sai OTP
        authedPost("/auth/password/change", token,
                Map.of("currentPassword", OLD_PASSWORD, "otpCode", "000000", "newPassword", NEW_PASSWORD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }
}
