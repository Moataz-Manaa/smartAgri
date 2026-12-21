import logging
import os
from contextlib import asynccontextmanager
from pathlib import Path
from pickle import UnpicklingError
from typing import Annotated, Literal

from fastapi import FastAPI, File, Form, HTTPException, Request, UploadFile
from pydantic import BaseModel, Field

from inference import PhotoInvalide, charger_moteur


logger = logging.getLogger("uvicorn.error")


def dossier_modele() -> Path:
    # Sans variable, le modèle du dépôt local ; dans Docker, la variable donne le dossier monté.
    dossier_configure = os.getenv("SMARTAGRI_ML_MODEL_DIR")
    if dossier_configure:
        return Path(dossier_configure)
    return Path(__file__).resolve().parents[2] / "datasets" / "modeles" / "mobilenetv2-v1"


@asynccontextmanager
async def demarrer_service(app: FastAPI):
    dossier = dossier_modele()
    app.state.moteur = None
    try:
        app.state.moteur = charger_moteur(dossier)
    except (OSError, KeyError, TypeError, ValueError, RuntimeError, EOFError, UnpicklingError) as erreur:
        logger.warning("Modèle de diagnostic indisponible (%s) : %s", dossier, erreur)
    else:
        logger.info("Modèle de diagnostic chargé : %s", app.state.moteur.version)
    yield


app = FastAPI(title="SmartAgri - Service ML", lifespan=demarrer_service)


class ReponseDiagnostic(BaseModel):
    statut: Literal["A_EXAMINER", "RESULTAT_INCERTAIN", "CULTURE_NON_COUVERTE"]
    categorie: str | None
    score: Annotated[float, Field(ge=0, le=1)] | None
    version_modele: str = Field(min_length=1)


class DetailErreurDiagnostic(BaseModel):
    code: Literal["PHOTO_VIDE", "PHOTO_INVALIDE", "MODELE_INDISPONIBLE"]
    message: str


class ErreurDiagnostic(BaseModel):
    detail: DetailErreurDiagnostic


@app.get("/sante")
def verifier_sante() -> dict[str, str]:
    return {"statut": "ok"}


@app.post(
    "/diagnostic",
    response_model=ReponseDiagnostic,
    responses={
        400: {"model": ErreurDiagnostic, "description": "Photo vide ou illisible"},
        503: {"model": ErreurDiagnostic, "description": "Modèle indisponible"},
    },
)
def diagnostiquer(
    request: Request,
    photo: Annotated[UploadFile, File(description="Photo de la plante")],
    culture: Annotated[str, Form(min_length=1, max_length=100, pattern=r"\S", description="Culture de la plantation")],
):
    if photo.size == 0:
        detail = DetailErreurDiagnostic(code="PHOTO_VIDE", message="La photo est vide.")
        raise HTTPException(status_code=400, detail=detail.model_dump())

    moteur = request.app.state.moteur
    if moteur is None:
        detail = DetailErreurDiagnostic(code="MODELE_INDISPONIBLE", message="Le modèle de diagnostic est indisponible.")
        raise HTTPException(status_code=503, detail=detail.model_dump())

    try:
        resultat = moteur.diagnostiquer(photo.file, culture)
    except PhotoInvalide as erreur:
        detail = DetailErreurDiagnostic(code="PHOTO_INVALIDE", message=str(erreur))
        raise HTTPException(status_code=400, detail=detail.model_dump()) from erreur
    return ReponseDiagnostic(**resultat, version_modele=moteur.version)
