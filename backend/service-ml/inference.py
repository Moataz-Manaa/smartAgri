import hashlib
import json
from io import BytesIO
from pathlib import Path
from typing import BinaryIO

import torch
from PIL import Image, ImageOps
from torchvision import transforms
from torchvision.models import mobilenet_v2

from politique_diagnostic import decider, trouver_culture


class PhotoInvalide(ValueError):
    pass


class MoteurDiagnostic:
    def __init__(self, modele, transformer, politique):
        self.modele = modele
        self.transformer = transformer
        self.politique = politique
        self.version = politique["version_modele"]

    def preparer_photo(self, fichier: BinaryIO):
        try:
            with Image.open(fichier) as photo:
                image = ImageOps.exif_transpose(photo).convert("RGB")
        except (OSError, ValueError, Image.DecompressionBombError) as erreur:
            raise PhotoInvalide("Le fichier doit contenir une image lisible.") from erreur
        return self.transformer(image)

    def diagnostiquer(self, fichier: BinaryIO, culture: str):
        image = self.preparer_photo(fichier)
        seuils = self.politique["seuils"]
        culture_modele = trouver_culture(culture, seuils)
        scores = []
        if culture_modele is not None and seuils[culture_modele] is not None:
            with torch.inference_mode():
                scores = self.modele(image.unsqueeze(0))[0].tolist()
        return decider(culture, scores, self.politique)


def charger_moteur(dossier: Path) -> MoteurDiagnostic:
    chemin_politique = dossier / "politique" / "politique.json"
    politique = json.loads(chemin_politique.read_text(encoding="utf-8"))
    archive = (dossier / "modele.pt").read_bytes()
    if hashlib.sha256(archive).hexdigest() != politique["modele_sha256"]:
        raise ValueError("L’empreinte des poids diffère de celle attendue par la politique.")

    checkpoint = torch.load(BytesIO(archive), map_location="cpu", weights_only=True)
    informations = checkpoint["informations"]
    if informations["architecture"] != "mobilenet_v2":
        raise ValueError("L’architecture du modèle n’est pas prise en charge.")
    if (
        informations["classes"] != politique["classes"]
        or informations["manifeste_sha256"] != politique["manifeste_sha256"]
    ):
        raise ValueError("Les classes ou le jeu d’entraînement diffèrent de ceux de la politique.")

    cultures = {classe["culture"] for classe in informations["classes"]}
    version = politique["version_modele"]
    seuils = politique["seuils"]
    if (
        not isinstance(version, str)
        or not version.strip()
        or politique["score"] != "softmax_parmi_les_classes_de_la_culture"
        or not isinstance(seuils, dict)
        or set(seuils) != cultures
    ):
        raise ValueError("La politique de diagnostic est incompatible avec le modèle.")
    for seuil in seuils.values():
        if seuil is not None and not 0 <= seuil <= 1:
            raise ValueError("Un seuil de diagnostic est en dehors de l’intervalle [0, 1].")

    pretraitement = informations["pretraitement"]
    if (
        pretraitement["mode"] != "RGB"
        or pretraitement["interpolation"] != "bilineaire"
        or pretraitement["orientation_exif"] is not True
    ):
        raise ValueError("Le prétraitement du modèle n’est pas pris en charge.")
    transformer = transforms.Compose([
        transforms.Resize(tuple(pretraitement["taille"]), interpolation=transforms.InterpolationMode.BILINEAR),
        transforms.ToTensor(),
        transforms.Normalize(pretraitement["moyenne"], pretraitement["ecart_type"]),
    ])

    modele = mobilenet_v2(weights=None, num_classes=len(informations["classes"]))
    modele.load_state_dict(checkpoint["poids"], strict=True)
    modele.eval()
    return MoteurDiagnostic(modele, transformer, politique)
