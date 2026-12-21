<#-- Invitation envoyée par l'administrateur : identifiant de connexion et lien pour choisir le mot de passe. -->
<#import "template.ftl" as layout>
<@layout.emailLayout>
<h1 style="margin:0 0 16px;font-size:20px;color:#0f172a;">${msg("smartagriInvitationTitre")}</h1>
<p style="margin:0 0 12px;">${msg("smartagriBonjour", user.firstName!"")}</p>
<p style="margin:0 0 16px;">${msg("smartagriInvitationIntro")}</p>
<table role="presentation" cellpadding="0" cellspacing="0" style="width:100%;background:#ecfdf5;border-radius:8px;">
  <tr>
    <td style="padding:14px 16px;">
      <span style="display:block;font-size:12px;color:#065f46;">${msg("smartagriIdentifiant")}</span>
      <span style="display:block;font-size:18px;font-weight:bold;color:#064e3b;font-family:Consolas,monospace;">${user.username}</span>
    </td>
  </tr>
</table>
<@layout.bouton lien=link libelle=msg("smartagriInvitationBouton") />
<p style="margin:0 0 12px;">${msg("smartagriLienExpire", linkExpirationFormatter(linkExpiration))}</p>
<p style="margin:0;color:#475569;">${msg("smartagriInvitationRegles")}</p>
</@layout.emailLayout>
