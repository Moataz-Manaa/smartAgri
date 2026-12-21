package com.example.backend.service.impl;

import com.example.backend.entity.Affectation;
import com.example.backend.entity.Alerte;
import com.example.backend.entity.Diagnostic;
import com.example.backend.entity.Parcelle;
import com.example.backend.entity.Plantation;
import com.example.backend.entity.Utilisateur;
import com.example.backend.enums.TypeAlerte;
import com.example.backend.repository.AffectationRepository;
import com.example.backend.service.CompteKeycloakService;
import com.example.backend.service.NotificationEmailService;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskExecutor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.util.HtmlUtils;

import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@Slf4j
public class NotificationEmailServiceImpl implements NotificationEmailService {
    // Comme dans l'application : les prévisions en UTC, les autres dates à l'heure locale.
    private static final DateTimeFormatter FORMAT_DATE_UTC =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm 'UTC'").withZone(ZoneOffset.UTC);
    private static final int ALERTES_AFFICHEES = 10;
    private static final String PIED_DE_PAGE =
            "Cet e-mail a été envoyé automatiquement par SmartAgri. Ne répondez pas à ce message.";

    private final ObjectProvider<JavaMailSender> serveurMail;
    private final AffectationRepository affectationRepository;
    private final CompteKeycloakService compteKeycloakService;
    private final TaskExecutor executeur;
    private final String expediteur;
    private final String lienApplication;
    private final DateTimeFormatter formatDateLocale;

    public NotificationEmailServiceImpl(ObjectProvider<JavaMailSender> serveurMail,
            AffectationRepository affectationRepository, CompteKeycloakService compteKeycloakService,
            @Qualifier("applicationTaskExecutor") TaskExecutor executeur,
            @Value("${app.emails.expediteur}") String expediteur,
            @Value("${app.emails.lien-application}") String lienApplication,
            @Value("${app.emails.fuseau-horaire}") String fuseauHoraire) {
        this.serveurMail = serveurMail;
        this.affectationRepository = affectationRepository;
        this.compteKeycloakService = compteKeycloakService;
        this.executeur = executeur;
        this.expediteur = expediteur;
        this.lienApplication = lienApplication;
        this.formatDateLocale = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm")
                .withZone(ZoneId.of(fuseauHoraire));
    }

    @Override
    public void avisDiagnosticDonne(Diagnostic diagnostic) {
        Plantation plantation = diagnostic.getPlantation();
        Utilisateur agronome = diagnostic.getAuteurAvis();
        List<Ligne> details = new ArrayList<>();
        details.add(new Ligne("Avis", switch (diagnostic.getDecisionAvis()) {
            case CONFIRME -> "Proposition confirmée";
            case CORRIGE -> "Résultat corrigé";
            case INCERTAIN -> "Résultat incertain";
        }));
        if (diagnostic.getCategorieRetenue() != null) {
            details.add(new Ligne("Résultat retenu", diagnostic.getCategorieRetenue()));
        }
        details.add(new Ligne("Commentaire", diagnostic.getCommentaireAvis()));
        if (diagnostic.getRecommandation() != null) {
            details.add(new Ligne("Recommandation", diagnostic.getRecommandation()));
        }
        Contenu contenu = new Contenu(
                "SmartAgri : l’agronome a donné son avis sur votre diagnostic",
                "Avis de l’agronome sur votre photo",
                List.of(agronome.getPrenom() + " " + agronome.getNom() + " a examiné la photo envoyée le "
                        + formatDateLocale.format(diagnostic.getDateDemande()) + " pour la plantation « "
                        + nomPlantation(plantation) + " » de la parcelle « "
                        + plantation.getParcelle().getNom() + " »."),
                details,
                "Voir le diagnostic",
                lienApplication + "/diagnostics/" + diagnostic.getId());
        envoyerApresValidation(List.of(destinataire(diagnostic.getAuteur())), contenu);
    }

    @Override
    public void alertesCritiques(Parcelle parcelle, List<Alerte> alertes) {
        if (alertes.isEmpty()) return;
        Map<Long, Destinataire> destinataires = new LinkedHashMap<>();
        for (Affectation affectation : affectationRepository.findByParcelle_IdOrderByIdDesc(parcelle.getId())) {
            Utilisateur utilisateur = affectation.getUtilisateur();
            destinataires.putIfAbsent(utilisateur.getId(), destinataire(utilisateur));
        }
        if (destinataires.isEmpty()) return;

        List<Alerte> triees = alertes.stream().sorted(Comparator.comparing(Alerte::getDatePrevision)).toList();
        List<Ligne> details = new ArrayList<>();
        for (Alerte alerte : triees.subList(0, Math.min(triees.size(), ALERTES_AFFICHEES))) {
            details.add(new Ligne(libelle(alerte.getType()) + ", " + FORMAT_DATE_UTC.format(alerte.getDatePrevision()),
                    nombre(alerte.getValeur()) + " " + alerte.getUnite() + " (seuil critique "
                            + (alerte.getType() == TypeAlerte.GEL ? "≤ " : "≥ ") + nombre(alerte.getSeuil())
                            + " " + alerte.getUnite() + ")"));
        }
        List<String> paragraphes = new ArrayList<>();
        paragraphes.add("Les prévisions annoncent des conditions critiques sur la parcelle « " + parcelle.getNom()
                + " » de l’exploitation « " + parcelle.getExploitation().getNom() + " ».");
        if (triees.size() > ALERTES_AFFICHEES) {
            paragraphes.add("Les " + ALERTES_AFFICHEES + " premières échéances sur " + triees.size()
                    + " sont listées ci-dessous.");
        }
        paragraphes.add("Ces valeurs sont estimées au point de l’exploitation : vérifiez la situation sur place.");
        Contenu contenu = new Contenu(
                "SmartAgri : alerte météo critique, parcelle « " + parcelle.getNom() + " »",
                "Alerte météo critique",
                paragraphes,
                details,
                "Voir les alertes",
                lienApplication + "/alertes");
        envoyerApresValidation(List.copyOf(destinataires.values()), contenu);
    }

    // Les données sont lues maintenant, pendant la transaction ; l'envoi attend sa validation,
    // puis part en arrière-plan : la requête n'attend ni Keycloak ni le serveur d'e-mail.
    private void envoyerApresValidation(List<Destinataire> destinataires, Contenu contenu) {
        Runnable envoi = () -> executeur.execute(
                () -> destinataires.forEach(destinataire -> envoyer(destinataire, contenu)));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    envoi.run();
                }
            });
        } else {
            envoi.run();
        }
    }

    private void envoyer(Destinataire destinataire, Contenu contenu) {
        JavaMailSender mail = serveurMail.getIfAvailable();
        if (mail == null) {
            log.debug("Aucun serveur d'e-mail configuré : « {} » non envoyé", contenu.sujet());
            return;
        }
        try {
            if (!compteActif(destinataire.keycloakId())) return;
            MimeMessage message = mail.createMimeMessage();
            MimeMessageHelper redaction = new MimeMessageHelper(message, true, "UTF-8");
            redaction.setFrom(expediteur, "SmartAgri");
            redaction.setTo(destinataire.email());
            redaction.setSubject(contenu.sujet());
            redaction.setText(texte(destinataire, contenu), html(destinataire, contenu));
            mail.send(message);
        } catch (Exception exception) {
            // Ni l'adresse ni le message d'erreur : ils pourraient contenir des données personnelles.
            log.warn("E-mail « {} » non envoyé ({})", contenu.sujet(), exception.getClass().getSimpleName());
        }
    }

    private boolean compteActif(String keycloakId) {
        UserRepresentation compte = compteKeycloakService.consulter(keycloakId);
        return compte != null && Boolean.TRUE.equals(compte.isEnabled());
    }

    private String texte(Destinataire destinataire, Contenu contenu) {
        StringBuilder texte = new StringBuilder(contenu.titre()).append("\n\n")
                .append("Bonjour ").append(destinataire.prenom()).append(",\n\n");
        contenu.paragraphes().forEach(paragraphe -> texte.append(paragraphe).append("\n\n"));
        contenu.details().forEach(ligne -> texte.append(ligne.libelle()).append(" : ").append(ligne.valeur()).append("\n"));
        texte.append("\n").append(contenu.libelleBouton()).append(" :\n").append(contenu.lien()).append("\n\n")
                .append("--\n").append(PIED_DE_PAGE).append("\n");
        return texte.toString();
    }

    // Mise en page reprise des e-mails de compte Keycloak : tableaux et styles en ligne.
    private String html(Destinataire destinataire, Contenu contenu) {
        StringBuilder corps = new StringBuilder()
                .append("<h1 style=\"margin:0 0 16px;font-size:20px;line-height:1.3;\">")
                .append(echapper(contenu.titre())).append("</h1>")
                .append("<p style=\"margin:0 0 12px;\">Bonjour ").append(echapper(destinataire.prenom())).append(",</p>");
        contenu.paragraphes().forEach(paragraphe ->
                corps.append("<p style=\"margin:0 0 12px;\">").append(echapper(paragraphe)).append("</p>"));
        corps.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"margin:16px 0;background:#ecfdf5;border-radius:8px;\">");
        contenu.details().forEach(ligne -> corps
                .append("<tr><td style=\"padding:10px 16px 0;font-size:13px;color:#475569;\">")
                .append(echapper(ligne.libelle())).append("</td></tr>")
                .append("<tr><td style=\"padding:2px 16px 10px;font-size:15px;color:#0f172a;white-space:pre-line;\">")
                .append(echapper(ligne.valeur())).append("</td></tr>"));
        String lien = echapper(contenu.lien());
        corps.append("</table>")
                .append("<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:24px 0 8px;\">")
                .append("<tr><td style=\"background:#047857;border-radius:8px;\"><a href=\"").append(lien)
                .append("\" style=\"display:inline-block;padding:12px 22px;font-size:15px;font-weight:bold;")
                .append("color:#ffffff;text-decoration:none;\">").append(echapper(contenu.libelleBouton()))
                .append("</a></td></tr></table>")
                .append("<p style=\"margin:0;font-size:12px;color:#64748b;word-break:break-all;\">")
                .append("Si le bouton ne fonctionne pas, copiez ce lien dans votre navigateur : <a href=\"")
                .append(lien).append("\" style=\"color:#047857;\">").append(lien).append("</a></p>");
        return "<!DOCTYPE html><html lang=\"fr\"><head><meta charset=\"UTF-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"></head>"
                + "<body style=\"margin:0;padding:0;background:#f1f5f9;font-family:Arial,Helvetica,sans-serif;color:#0f172a;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:#f1f5f9;padding:24px 12px;\">"
                + "<tr><td align=\"center\"><table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"max-width:560px;\">"
                + "<tr><td style=\"padding:0 4px 16px;font-size:22px;font-weight:bold;color:#047857;\">SmartAgri</td></tr>"
                + "<tr><td style=\"background:#ffffff;border:1px solid #e2e8f0;border-top:4px solid #047857;border-radius:12px;"
                + "padding:28px 28px 24px;font-size:15px;line-height:1.6;\">" + corps + "</td></tr>"
                + "<tr><td style=\"padding:16px 4px 0;font-size:12px;line-height:1.5;color:#64748b;\">"
                + echapper(PIED_DE_PAGE) + "</td></tr></table></td></tr></table></body></html>";
    }

    private static String echapper(String valeur) {
        return HtmlUtils.htmlEscape(valeur, "UTF-8");
    }

    private static String nomPlantation(Plantation plantation) {
        return plantation.getVariete().getCulture().getNom() + " " + plantation.getVariete().getNom();
    }

    private static String libelle(TypeAlerte type) {
        return switch (type) {
            case CHALEUR -> "Chaleur";
            case GEL -> "Gel";
            case PLUIE_IMPORTANTE -> "Pluie importante sur 3 h";
        };
    }

    private static String nombre(Double valeur) {
        return String.format(Locale.FRANCE, "%.1f", valeur);
    }

    private static Destinataire destinataire(Utilisateur utilisateur) {
        return new Destinataire(utilisateur.getKeycloakId(), utilisateur.getEmail(), utilisateur.getPrenom());
    }

    private record Destinataire(String keycloakId, String email, String prenom) {
    }

    private record Ligne(String libelle, String valeur) {
    }

    private record Contenu(String sujet, String titre, List<String> paragraphes, List<Ligne> details,
            String libelleBouton, String lien) {
    }
}
