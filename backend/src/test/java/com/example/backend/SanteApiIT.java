package com.example.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Le contrôle d'état est lu sans jeton par Docker et Jenkins ; le reste de l'API reste protégé.
@ActiveProfiles("test")
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:smartagri-sante;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class SanteApiIT {
    @Autowired MockMvc api;

    @Test void leControleDEtatRepondSansJeton() throws Exception {
        api.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test void lApiRefuseUneRequeteSansJeton() throws Exception {
        api.perform(get("/api/cultures")).andExpect(status().isUnauthorized());
    }

    @Test void lesAutresPointsActuatorRestentProteges() throws Exception {
        api.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
    }
}
