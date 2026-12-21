"""Décisions du prototype de diagnostic SmartAgri."""

import math
import unicodedata


# Autres noms acceptés pour les cultures du modèle, déjà écrits sous leur forme normalisée.
SYNONYMES_CULTURES = {
    "tomato": "tomate",
    "tomatoe": "tomate",
    "potato": "pomme de terre",
    "potatoe": "pomme de terre",
    "patate": "pomme de terre",
    "wheat": "ble",
    "ble dur": "ble",
    "ble tendre": "ble",
}


def nom_normalise(culture):
    """Rend comparables les noms du catalogue et ceux du modèle.

    Ignore la casse, les accents, les tirets, les espaces en trop et le pluriel simple
    en « s » ou « x », puis applique les synonymes connus.
    Exemples : « Pommes-de-terre » et « Potato » donnent « pomme de terre ».
    """
    sans_accents = "".join(
        caractere
        for caractere in unicodedata.normalize("NFKD", culture)
        if not unicodedata.combining(caractere)
    )
    texte = sans_accents.casefold()
    for separateur in "-_'’":
        texte = texte.replace(separateur, " ")
    mots = []
    for mot in texte.split():
        if len(mot) > 3 and mot[-1] in "sx":
            mot = mot[:-1]
        mots.append(mot)
    nom = " ".join(mots)
    return SYNONYMES_CULTURES.get(nom, nom)


def trouver_culture(culture, cultures):
    nom = nom_normalise(culture)
    return next((candidate for candidate in cultures if nom_normalise(candidate) == nom), None)


def categorie_et_score(culture, classes, scores):
    """Calcule le score du meilleur résultat parmi les classes de la culture."""
    if len(classes) != len(scores):
        raise ValueError("Le nombre de scores ne correspond pas aux classes du modèle.")
    candidats = [
        (categorie, score)
        for (nom, categorie), score in zip(classes, scores)
        if nom_normalise(nom) == nom_normalise(culture)
    ]
    if not candidats or any(not math.isfinite(score) for _, score in candidats):
        raise ValueError("Les scores de cette culture sont invalides.")
    categorie, maximum = max(candidats, key=lambda candidat: candidat[1])
    normalisation = sum(math.exp(score - maximum) for _, score in candidats)
    return categorie, 1.0 / normalisation


def decider(culture, scores, politique):
    """Retourne une proposition à examiner ou un motif de prise en charge humaine."""
    classes = [(ligne["culture"], ligne["categorie"]) for ligne in politique["classes"]]
    culture_modele = trouver_culture(culture, politique["seuils"])
    if culture_modele is None:
        return {"statut": "CULTURE_NON_COUVERTE", "categorie": None, "score": None}
    seuil = politique["seuils"][culture_modele]
    if seuil is None:
        return {"statut": "RESULTAT_INCERTAIN", "categorie": None, "score": None}
    categorie, score = categorie_et_score(culture_modele, classes, scores)
    if score < seuil:
        return {"statut": "RESULTAT_INCERTAIN", "categorie": None, "score": score}
    return {"statut": "A_EXAMINER", "categorie": categorie, "score": score}
