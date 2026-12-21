#!/bin/sh
# Réglages de la page de connexion du realm smartagri.
# Exécuté dans le conteneur Keycloak par appliquer-reglages-connexion.ps1.
# Le mot de passe administrateur arrive par la variable KC_ADMIN_PASSWORD.
set -e

KCADM=/opt/keycloak/bin/kcadm.sh
CONFIG=/tmp/kcadm-smartagri.config

"$KCADM" config credentials --config "$CONFIG" \
  --server http://localhost:8080 --realm master \
  --user "$KC_ADMIN_USER" --password "$KC_ADMIN_PASSWORD"

# Thème SmartAgri, français par défaut, case « Rester connecté ».
# Blocage temporaire après 5 échecs : 1 minute, puis plus long, au plus 15 minutes.
# Règle de mot de passe alignée sur le backend : 8 à 128 caractères.
# E-mails : thème SmartAgri, « Mot de passe oublié » activé.
# Lien d'invitation envoyé par l'administrateur valable 3 jours, lien « oublié » 30 minutes.
# Envoi par Mailpit (serveur de développement qui capte les e-mails) sur le réseau Docker smartagri.
"$KCADM" update realms/smartagri --config "$CONFIG" \
  -s loginTheme=smartagri \
  -s displayName=SmartAgri \
  -s internationalizationEnabled=true \
  -s 'supportedLocales=["fr"]' \
  -s defaultLocale=fr \
  -s rememberMe=true \
  -s bruteForceProtected=true \
  -s permanentLockout=false \
  -s failureFactor=5 \
  -s waitIncrementSeconds=60 \
  -s maxFailureWaitSeconds=900 \
  -s maxDeltaTimeSeconds=43200 \
  -s 'passwordPolicy=length(8) and maxLength(128) and notUsername and notEmail' \
  -s emailTheme=smartagri \
  -s resetPasswordAllowed=true \
  -s actionTokenGeneratedByAdminLifespan=259200 \
  -s actionTokenGeneratedByUserLifespan=1800 \
  -s "smtpServer={\"host\":\"${SMTP_HOTE:-smartagri-mailpit}\",\"port\":\"${SMTP_PORT:-1025}\",\"from\":\"no-reply@smartagri.local\",\"fromDisplayName\":\"SmartAgri\",\"auth\":\"false\",\"ssl\":\"false\",\"starttls\":\"false\"}"

"$KCADM" get realms/smartagri --config "$CONFIG" \
  --fields loginTheme,emailTheme,displayName,defaultLocale,supportedLocales,rememberMe,bruteForceProtected,failureFactor,passwordPolicy,resetPasswordAllowed,actionTokenGeneratedByAdminLifespan,actionTokenGeneratedByUserLifespan,smtpServer

rm -f "$CONFIG"
