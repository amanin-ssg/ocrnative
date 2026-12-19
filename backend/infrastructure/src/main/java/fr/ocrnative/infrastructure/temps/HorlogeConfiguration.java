package fr.ocrnative.infrastructure.temps;

import fr.ocrnative.domain.Horloge;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
class HorlogeConfiguration {

    @Bean
    Horloge horloge() {
        return new HorlogeSysteme(Clock.systemUTC());
    }
}
