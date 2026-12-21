# Service FastAPI du diagnostic par photo. Le modèle n'est pas dans l'image :
# il est monté en lecture seule dans /modele (voir docker-compose.yml).
FROM python:3.11-slim
WORKDIR /service
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY main.py inference.py politique_diagnostic.py ./
RUN useradd --system smartagri
USER smartagri
ENV SMARTAGRI_ML_MODEL_DIR=/modele
EXPOSE 8000
CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000"]
