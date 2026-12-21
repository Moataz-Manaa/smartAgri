# Installe le thème SmartAgri dans le conteneur Keycloak existant
# et applique les réglages de connexion au realm smartagri.
#
# Usage, depuis la racine du projet :
#   .\keycloak\appliquer-reglages-connexion.ps1
# Le mot de passe de l'administrateur Keycloak (realm master) est demandé sans être affiché.

param(
    [string]$Conteneur = "smartagri-keycloak",
    [string]$Administrateur = "admin"
)

$ErrorActionPreference = "Stop"
$dossier = $PSScriptRoot

Write-Host "Copie du thème dans $Conteneur..."
docker cp "$dossier\themes\smartagri" "${Conteneur}:/opt/keycloak/themes/"
docker cp "$dossier\reglages-connexion.sh" "${Conteneur}:/tmp/reglages-connexion.sh"

$secret = Read-Host "Mot de passe de l'administrateur Keycloak ($Administrateur)" -AsSecureString
$env:KC_ADMIN_USER = $Administrateur
$env:KC_ADMIN_PASSWORD = [System.Net.NetworkCredential]::new("", $secret).Password

try {
    docker exec -e KC_ADMIN_USER -e KC_ADMIN_PASSWORD $Conteneur sh /tmp/reglages-connexion.sh
    if ($LASTEXITCODE -ne 0) { throw "Les réglages n'ont pas pu être appliqués." }
    Write-Host "Réglages appliqués. Ouvrez http://localhost:4200/connexion pour vérifier."
}
finally {
    Remove-Item Env:KC_ADMIN_PASSWORD -ErrorAction SilentlyContinue
    Remove-Item Env:KC_ADMIN_USER -ErrorAction SilentlyContinue
    # docker cp crée le fichier au nom de root : seul root peut le supprimer.
    docker exec -u 0 $Conteneur rm -f /tmp/reglages-connexion.sh | Out-Null
}
