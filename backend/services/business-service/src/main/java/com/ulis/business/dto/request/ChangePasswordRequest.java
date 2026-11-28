package com.ulis.business.dto.request;

import com.ulis.business.constants.AuthConstants;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Đổi mật khẩu cho tài khoản đã đăng nhập (user & admin) kèm xác thực OTP.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChangePasswordRequest {

    @NotBlank(message = "{auth.password.currentRequired}")
    private String currentPassword;

    @NotBlank(message = "{auth.otp.required}")
    @Pattern(regexp = AuthConstants.OTP_CODE_REGEX, message = "{auth.otp.format}")
    private String otpCode;

    @NotBlank(message = "{auth.password.required}")
    @Size(min = 8, max = 64, message = "{auth.password.length}")
    private String newPassword;
}
