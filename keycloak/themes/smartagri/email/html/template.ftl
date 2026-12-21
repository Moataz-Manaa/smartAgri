<#-- Mise en page commune des e-mails SmartAgri : tableaux et styles en ligne pour les messageries. -->
<#macro emailLayout>
<html lang="${locale.language}">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
</head>
<body style="margin:0;padding:0;background:#f1f5f9;font-family:Arial,Helvetica,sans-serif;color:#0f172a;">
  <table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="background:#f1f5f9;padding:24px 12px;">
    <tr>
      <td align="center">
        <table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="max-width:560px;">
          <tr>
            <td style="padding:0 4px 16px;font-size:22px;font-weight:bold;color:#047857;">SmartAgri</td>
          </tr>
          <tr>
            <td style="background:#ffffff;border:1px solid #e2e8f0;border-top:4px solid #047857;border-radius:12px;padding:28px 28px 24px;font-size:15px;line-height:1.6;">
              <#nested>
            </td>
          </tr>
          <tr>
            <td style="padding:16px 4px 0;font-size:12px;line-height:1.5;color:#64748b;">
              ${msg("smartagriPiedDePage")}
            </td>
          </tr>
        </table>
      </td>
    </tr>
  </table>
</body>
</html>
</#macro>

<#-- Bouton principal, avec le lien en clair dessous si le bouton ne s'affiche pas. -->
<#macro bouton lien libelle>
<table role="presentation" cellpadding="0" cellspacing="0" style="margin:24px 0 8px;">
  <tr>
    <td style="background:#047857;border-radius:8px;">
      <a href="${lien}" style="display:inline-block;padding:12px 22px;font-size:15px;font-weight:bold;color:#ffffff;text-decoration:none;">${libelle}</a>
    </td>
  </tr>
</table>
<p style="margin:0 0 16px;font-size:12px;color:#64748b;word-break:break-all;">
  ${msg("smartagriLienSecours")} <a href="${lien}" style="color:#047857;">${lien}</a>
</p>
</#macro>
