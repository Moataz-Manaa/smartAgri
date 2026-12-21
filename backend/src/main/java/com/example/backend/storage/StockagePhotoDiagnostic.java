package com.example.backend.storage;

import com.example.backend.dto.diagnostic.PhotoDiagnosticResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@Slf4j
public class StockagePhotoDiagnostic {
    private static final int TAILLE_MAX = 5 * 1024 * 1024;
    private static final long PIXELS_MAX = 64_000_000;

    private final Path dossier;

    public StockagePhotoDiagnostic(
            @Value("${SMARTAGRI_DIAGNOSTIC_PHOTOS_DIR:./data/photos-diagnostic}") String dossier) {
        this.dossier = Path.of(dossier).toAbsolutePath().normalize();
    }

    public String enregistrer(MultipartFile photo) {
        byte[] contenu = lireTeleversement(photo);
        String extension = verifierImage(contenu);
        Path fichier = null;
        try {
            Files.createDirectories(dossier);
            fichier = Files.createTempFile(dossier, "photo-", extension);
            Files.write(fichier, contenu);
            return fichier.getFileName().toString();
        } catch (IOException exception) {
            if (fichier != null) {
                supprimer(fichier.getFileName().toString());
            }
            log.warn("Écriture de la photo de diagnostic impossible", exception);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Stockage des photos indisponible");
        }
    }

    public PhotoDiagnosticResponse lire(String nom) {
        if (nom == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Photo introuvable");
        }
        Path fichier = dossier.resolve(nom).normalize();
        if (!dossier.equals(fichier.getParent()) || !Files.isRegularFile(fichier, LinkOption.NOFOLLOW_LINKS)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Photo introuvable");
        }

        MediaType type = nom.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        try (InputStream flux = Files.newInputStream(fichier, LinkOption.NOFOLLOW_LINKS)) {
            byte[] contenu = flux.readNBytes(TAILLE_MAX + 1);
            if (contenu.length == 0 || contenu.length > TAILLE_MAX) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Photo indisponible");
            }
            return new PhotoDiagnosticResponse(type, contenu);
        } catch (IOException exception) {
            log.warn("Lecture de la photo de diagnostic impossible", exception);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Photo indisponible");
        }
    }

    public void supprimer(String nom) {
        try {
            Files.deleteIfExists(dossier.resolve(nom));
        } catch (IOException exception) {
            log.warn("Suppression de la photo de diagnostic annulée impossible", exception);
        }
    }

    private byte[] lireTeleversement(MultipartFile photo) {
        if (photo == null || photo.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Une photo est obligatoire");
        }
        verifierTaille(photo.getSize());
        try (InputStream flux = photo.getInputStream()) {
            byte[] contenu = flux.readNBytes(TAILLE_MAX + 1);
            verifierTaille(contenu.length);
            return contenu;
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La photo est illisible");
        }
    }

    private void verifierTaille(long taille) {
        if (taille > TAILLE_MAX) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "La photo ne doit pas dépasser 5 Mo");
        }
    }

    private String verifierImage(byte[] contenu) {
        try (MemoryCacheImageInputStream flux = new MemoryCacheImageInputStream(new ByteArrayInputStream(contenu))) {
            Iterator<ImageReader> lecteurs = ImageIO.getImageReaders(flux);
            if (!lecteurs.hasNext()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La photo doit être un JPEG ou un PNG lisible");
            }
            ImageReader lecteur = lecteurs.next();
            try {
                String extension;
                if ("JPEG".equalsIgnoreCase(lecteur.getFormatName())) {
                    extension = ".jpg";
                } else if ("PNG".equalsIgnoreCase(lecteur.getFormatName())) {
                    extension = ".png";
                } else {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le format doit être JPEG ou PNG");
                }
                AtomicBoolean avertissement = new AtomicBoolean();
                lecteur.addIIOReadWarningListener((source, message) -> avertissement.set(true));
                lecteur.setInput(flux, false, true);
                int largeur = lecteur.getWidth(0);
                int hauteur = lecteur.getHeight(0);
                if (largeur <= 0 || hauteur <= 0 || (long) largeur * hauteur > PIXELS_MAX) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La photo doit faire au maximum 64 mégapixels");
                }
                // Vérifier que les pixels se décodent en limitant la taille du résultat en mémoire.
                int pas = Math.max(1, Math.max(largeur, hauteur) / 1_000);
                ImageReadParam lecture = lecteur.getDefaultReadParam();
                lecture.setSourceSubsampling(pas, pas, 0, 0);
                lecteur.read(0, lecture);
                if (avertissement.get()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La photo est tronquée ou endommagée");
                }
                return extension;
            } finally {
                lecteur.dispose();
            }
        } catch (IOException | IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La photo est illisible");
        }
    }
}
