UPDATE notification_templates
SET subject_template = 'Set Up Your Hospital Owner Account',
    body_template = $$
<div style="margin:0;background:#f4f7fb;padding:32px 16px;font-family:Arial,sans-serif;color:#243247">
  <div style="max-width:600px;margin:0 auto;background:#ffffff;border:1px solid #e5eaf0;border-radius:12px;overflow:hidden">
    <div style="padding:28px 32px;background:#12304a;color:#ffffff;font-size:20px;font-weight:700">HMS SaaS</div>
    <div style="padding:32px">
      <h1 style="margin:0 0 16px;font-size:24px;color:#172b4d">Set up your hospital owner account</h1>
      <p>Hello,</p>
      <p>Welcome to <strong>{{organizationName}}</strong>. Your Main Branch, <strong>{{mainBranchName}}</strong>, is ready for owner account setup.</p>
      <p>Hospital URL: <a href="{{hospitalUrl}}" style="color:#1769e0">{{hospitalUrl}}</a><br>Account Role: HOSPITAL_OWNER</p>
      <p>Use the secure invitation below to create your password. This single-use invitation expires after {{expiresInDays}} days.</p>
      <p style="margin:28px 0"><a href="{{inviteUrl}}" style="display:inline-block;padding:13px 22px;background:#1769e0;color:#ffffff;text-decoration:none;border-radius:6px;font-weight:700">Set Up Your Password</a></p>
      <p style="font-size:13px;color:#53657a">If the button does not open, copy and paste this address into your browser:<br><a href="{{inviteUrl}}" style="color:#1769e0;word-break:break-all">{{inviteUrl}}</a></p>
      <p>If you were not expecting this invitation, you can safely ignore this email.</p>
      <p>Thank you,<br>HMS SaaS</p>
    </div>
  </div>
</div>
$$,
    updated_at = now()
WHERE organization_id IS NULL
  AND code = 'HOSPITAL_OWNER_INVITATION'
  AND channel = 'EMAIL';
