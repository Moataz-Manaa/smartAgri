<#ftl output_format="plainText">
${msg("smartagriReinitialisationTitre")}

${msg("smartagriBonjour", user.firstName!"")}

${msg("smartagriReinitialisationIntro", user.username)}

${msg("smartagriReinitialisationBouton")} :
${link}

${msg("smartagriReinitialisationExpire", linkExpirationFormatter(linkExpiration))}

${msg("smartagriReinitialisationIgnorer")}

--
${msg("smartagriPiedDePage")}
