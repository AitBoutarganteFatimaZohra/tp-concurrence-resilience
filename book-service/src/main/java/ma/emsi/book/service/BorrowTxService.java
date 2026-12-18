package ma.emsi.book.service;

import ma.emsi.book.model.Book;
import ma.emsi.book.repository.BookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Partie transactionnelle de l'emprunt. La transaction (et donc le verrou MySQL)
 * est la plus courte possible : elle est validée AVANT l'appel à pricing-service.
 */
@Service
public class BorrowTxService {

    public record StockUpdate(Long bookId, String title, int stockLeft) {}

    private final BookRepository repository;

    public BorrowTxService(BookRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public StockUpdate decrementStock(Long bookId) {
        Book book = repository.findByIdForUpdate(bookId)
                .orElseThrow(() -> new BookNotFoundException(bookId));

        if (book.getStock() <= 0) {
            throw new OutOfStockException(bookId);
        }

        book.setStock(book.getStock() - 1);
        repository.save(book);
        return new StockUpdate(book.getId(), book.getTitle(), book.getStock());
    }
}
