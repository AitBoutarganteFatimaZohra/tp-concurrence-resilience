package ma.emsi.pricing;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/price")
public class PricingController {

    public record PriceResponse(Long bookId, double price) {}

    /** Prix déterministe (toujours > 0) calculé à partir de l'identifiant du livre. */
    @GetMapping("/{bookId}")
    public PriceResponse price(@PathVariable Long bookId) {
        double price = 5.0 + (bookId % 10) * 1.5;
        return new PriceResponse(bookId, price);
    }
}
