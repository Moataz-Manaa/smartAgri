<#ftl output_format="plainText">
${msg("smartagriInvitationTitre")}

${msg("smartagriBonjour", user.firstName!"")}

${msg("smartagriInvitationIntro")}

${msg("smartagriIdentifiant")} : ${user.username}

${msg("smartagriInvitationBouton")} :
${link}

${msg("smartagriLienExpire", linkExpirationFormatter(linkExpiration))}

${msg("smartagriInvitationRegles")}

--
${msg("smartagriPiedDePage")}
