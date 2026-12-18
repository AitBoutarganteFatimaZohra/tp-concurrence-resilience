package ma.emsi.book.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class PricingClient {

    public record PriceResponse(Long bookId, double price) {}

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public PricingClient(@Value("${pricing.url}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(500);
        factory.setReadTimeout(1000);
        this.restTemplate = new RestTemplate(factory);
        this.baseUrl = baseUrl;
    }

    /**
     * Retry (extérieur) -> CircuitBreaker (intérieur) -> appel HTTP.
     * Chaque tentative est donc comptée par le circuit breaker.
     * Le fallback est géré par l'appelant (BookService).
     */
    @Retry(name = "pricing")
    @CircuitBreaker(name = "pricing")
    public double fetchPrice(Long bookId) {
        PriceResponse response = restTemplate.getForObject(
                baseUrl + "/api/price/" + bookId, PriceResponse.class);
        if (response == null) {
            throw new IllegalStateException("Réponse pricing vide");
        }
        return response.price();
    }
}
