<#-- Demande « Mot de passe oublié » faite depuis la page de connexion. -->
<#import "template.ftl" as layout>
<@layout.emailLayout>
<h1 style="margin:0 0 16px;font-size:20px;color:#0f172a;">${msg("smartagriReinitialisationTitre")}</h1>
<p style="margin:0 0 12px;">${msg("smartagriBonjour", user.firstName!"")}</p>
<p style="margin:0 0 8px;">${msg("smartagriReinitialisationIntro", user.username)}</p>
<@layout.bouton lien=link libelle=msg("smartagriReinitialisationBouton") />
<p style="margin:0 0 12px;">${msg("smartagriReinitialisationExpire", linkExpirationFormatter(linkExpiration))}</p>
<p style="margin:0;color:#475569;">${msg("smartagriReinitialisationIgnorer")}</p>
</@layout.emailLayout>
