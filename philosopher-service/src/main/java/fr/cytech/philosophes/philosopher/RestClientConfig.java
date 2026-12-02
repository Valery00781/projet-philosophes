package fr.cytech.philosophes.philosopher;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    // @LoadBalanced : une URL comme http://supervisor-service/... est traduite
    // en vraie adresse (host:port) grâce à l'annuaire Eureka
    @Bean
    @LoadBalanced
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }
}