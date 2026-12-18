package ma.emsi.book.repository;

import jakarta.persistence.LockModeType;
import ma.emsi.book.model.Book;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long> {

    /**
     * SELECT ... FOR UPDATE : verrou pessimiste sur la ligne du livre.
     * Fonctionne entre plusieurs instances car le verrou est porté par MySQL.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Book b where b.id = :id")
    Optional<Book> findByIdForUpdate(@Param("id") Long id);
}
