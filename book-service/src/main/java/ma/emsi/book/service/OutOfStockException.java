package ma.emsi.book.service;

public class OutOfStockException extends RuntimeException {
    public OutOfStockException(Long id) {
        super("Stock épuisé pour le livre " + id);
    }
}
