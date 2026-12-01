package fr.cytech.philosophes.supervisor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SupervisorConfig {

    @Bean
    public ForkTable forkTable(@Value("${supervisor.forks}") int nbForks,
                               @Value("${supervisor.naive-delay-ms}") long naiveDelayMs) {
        return new ForkTable(nbForks, naiveDelayMs);
    }
}