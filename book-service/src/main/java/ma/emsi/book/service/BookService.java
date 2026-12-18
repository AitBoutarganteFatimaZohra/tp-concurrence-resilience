package ma.emsi.book.service;

import ma.emsi.book.client.PricingClient;
import ma.emsi.book.model.Book;
import ma.emsi.book.repository.BookRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class BookService {

    private static final Logger log = LoggerFactory.getLogger(BookService.class);
    public static final double FALLBACK_PRICE = 0.0;

    public record BorrowResult(Long bookId, String title, int stockLeft, double price, boolean fallback) {}

    private final BookRepository repository;
    private final BorrowTxService borrowTx;
    private final PricingClient pricingClient;

    public BookService(BookRepository repository, BorrowTxService borrowTx, PricingClient pricingClient) {
        this.repository = repository;
        this.borrowTx = borrowTx;
        this.pricingClient = pricingClient;
    }

    public Book create(Book book) {
        book.setId(null);
        return repository.save(book);
    }

    public List<Book> findAll() {
        return repository.findAll();
    }

    public Book findById(Long id) {
        return repository.findById(id).orElseThrow(() -> new BookNotFoundException(id));
    }

    public BorrowResult borrow(Long bookId) {
        // 1) décrément du stock sous verrou DB (transaction courte)
        BorrowTxService.StockUpdate update = borrowTx.decrementStock(bookId);

        // 2) prix via pricing-service, avec Retry + CircuitBreaker + fallback
        double price;
        boolean fallback = false;
        try {
            price = pricingClient.fetchPrice(bookId);
        } catch (Exception e) {
            log.warn("pricing-service indisponible ({}), fallback price={}", e.getClass().getSimpleName(), FALLBACK_PRICE);
            price = FALLBACK_PRICE;
            fallback = true;
        }
        return new BorrowResult(update.bookId(), update.title(), update.stockLeft(), price, fallback);
    }
}
