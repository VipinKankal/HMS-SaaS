UPDATE notification_templates
SET body_template = 'Hi {{firstName}}, your hospital password reset code is {{otp}}. Open {{forgotPasswordUrl}} and enter the code to choose a new password. It expires in {{expiresInMinutes}} minutes. If you did not request this, ignore this email.',
    updated_at = now()
WHERE code = 'HOSPITAL_PASSWORD_RESET_OTP'
  AND channel = 'EMAIL';
