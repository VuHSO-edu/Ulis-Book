import { useEffect, useState } from 'react';
import { App, Button, CustomModalForm, Form, Input, MaterialIcon } from '@ulis/components';
import { translate } from '@ulis/locale';
import {
  changePassword,
  extractErrorMessage,
  peekDevOtp,
  sendChangePasswordOtp,
} from '../services/auth';
import { useAuth } from '../store/useAuth';

const OTP_COOLDOWN_SECONDS = 60;

interface ChangePasswordFormValues {
  currentPassword: string;
  newPassword: string;
  confirmPassword: string;
  otpCode: string;
}

export interface ChangePasswordModalProps {
  open: boolean;
  onClose: () => void;
}

/**
 * Modal đổi mật khẩu kèm xác thực OTP qua email cho cả User và Admin.
 */
export default function ChangePasswordModal({ open, onClose }: ChangePasswordModalProps) {
  const [form] = Form.useForm<ChangePasswordFormValues>();
  const { message } = App.useApp();
  const user = useAuth((s) => s.user);

  const [isDirty, setIsDirty] = useState(false);
  const [sendingOtp, setSendingOtp] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [countdown, setCountdown] = useState(0);
  const [devOtpHint, setDevOtpHint] = useState('');

  useEffect(() => {
    if (!open) {
      form.resetFields();
      setIsDirty(false);
      setDevOtpHint('');
      setCountdown(0);
    }
  }, [open, form]);

  useEffect(() => {
    if (countdown <= 0) return;
    const timer = setInterval(() => setCountdown((c) => c - 1), 1000);
    return () => clearInterval(timer);
  }, [countdown]);

  const handleSendOtp = async () => {
    setSendingOtp(true);
    try {
      const res = await sendChangePasswordOtp();
      message.success(res.data?.message || translate('changePassword:otpSent'));
      setCountdown(OTP_COOLDOWN_SECONDS);
      if (user?.email) {
        try {
          const peek = await peekDevOtp(user.email);
          const code = peek.data?.data?.otpCode ?? '';
          if (/^\d{6}$/.test(code)) {
            setDevOtpHint(code);
          }
        } catch {
          // Bỏ qua khi không ở môi trường dev
        }
      }
    } catch (err) {
      message.error(extractErrorMessage(err) || translate('common:unknownError'));
    } finally {
      setSendingOtp(false);
    }
  };

  const handleSubmit = async () => {
    let values: ChangePasswordFormValues;
    try {
      values = await form.validateFields();
    } catch (errInfo: unknown) {
      const firstErrorField = (errInfo as { errorFields?: Array<{ name?: (string | number)[] }> })
        ?.errorFields?.[0]?.name;
      if (firstErrorField) {
        form.scrollToField(firstErrorField);
      }
      return;
    }

    setSubmitting(true);
    try {
      const res = await changePassword({
        currentPassword: values.currentPassword,
        otpCode: values.otpCode.trim(),
        newPassword: values.newPassword,
      });
      message.success(res.data?.message || translate('changePassword:success'));
      setIsDirty(false);
      form.resetFields();
      onClose();
    } catch (err) {
      message.error(extractErrorMessage(err) || translate('common:unknownError'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <CustomModalForm
      open={open}
      title={
        <span style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
          <MaterialIcon name="lock_reset" size={18} />
          <span>{translate('changePassword:title')}</span>
        </span>
      }
      isDirty={isDirty}
      confirmLoading={submitting}
      onClose={onClose}
      onSubmit={handleSubmit}
      width={520}
    >
      <p style={{ margin: '0 0 12px', color: '#475569', fontSize: 13 }}>
        {translate('changePassword:subtitle')}
      </p>

      <Form<ChangePasswordFormValues>
        form={form}
        layout="vertical"
        onValuesChange={() => setIsDirty(true)}
      >
        <Form.Item label={translate('changePassword:emailLabel')}>
          <Input value={user?.email ?? ''} disabled />
        </Form.Item>

        <Form.Item
          name="currentPassword"
          label={translate('changePassword:currentPassword')}
          rules={[
            {
              required: true,
              whitespace: true,
              message: translate('common:validation.required', {
                field: translate('changePassword:currentPassword'),
              }),
            },
          ]}
        >
          <Input.Password
            autoFocus
            placeholder={translate('changePassword:currentPasswordPlaceholder')}
          />
        </Form.Item>

        <Form.Item
          name="newPassword"
          label={translate('changePassword:newPassword')}
          rules={[
            {
              required: true,
              whitespace: true,
              message: translate('common:validation.required', {
                field: translate('changePassword:newPassword'),
              }),
            },
            {
              min: 8,
              max: 64,
              message: translate('changePassword:passwordLength'),
            },
          ]}
        >
          <Input.Password placeholder={translate('changePassword:newPasswordPlaceholder')} />
        </Form.Item>

        <Form.Item
          name="confirmPassword"
          label={translate('changePassword:confirmPassword')}
          dependencies={['newPassword']}
          rules={[
            {
              required: true,
              whitespace: true,
              message: translate('common:validation.required', {
                field: translate('changePassword:confirmPassword'),
              }),
            },
            ({ getFieldValue }) => ({
              validator(_, value) {
                if (!value || getFieldValue('newPassword') === value) {
                  return Promise.resolve();
                }
                return Promise.reject(new Error(translate('changePassword:passwordMismatch')));
              },
            }),
          ]}
        >
          <Input.Password placeholder={translate('changePassword:confirmPasswordPlaceholder')} />
        </Form.Item>

        <Form.Item
          name="otpCode"
          label={translate('changePassword:otpLabel')}
          extra={
            devOtpHint ? (
              <span style={{ fontSize: 12, color: '#1677ff' }}>
                {translate('changePassword:devOtpHint')} <strong>{devOtpHint}</strong>
              </span>
            ) : undefined
          }
          rules={[
            {
              required: true,
              whitespace: true,
              message: translate('common:validation.required', {
                field: translate('changePassword:otpLabel'),
              }),
            },
            {
              pattern: /^\d{6}$/,
              message: translate('changePassword:otpFormat'),
            },
          ]}
        >
          <div style={{ display: 'flex', gap: 8 }}>
            <Input
              maxLength={6}
              placeholder={translate('changePassword:otpPlaceholder')}
              style={{ flex: 1 }}
            />
            <Button
              type="default"
              loading={sendingOtp}
              disabled={countdown > 0}
              onClick={handleSendOtp}
            >
              {countdown > 0
                ? `${translate('changePassword:resendOtp')} (${countdown}s)`
                : translate('changePassword:sendOtp')}
            </Button>
          </div>
        </Form.Item>
      </Form>
    </CustomModalForm>
  );
}
