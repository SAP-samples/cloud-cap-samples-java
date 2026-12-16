package my.bookshop;

import static cds.gen.catalogservice.CatalogService_.BOOKS;
import static cds.gen.catalogservice.CatalogService_.REVIEWS;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import cds.gen.catalogservice.Books_;
import cds.gen.catalogservice.CatalogService;
import cds.gen.catalogservice.Reviews;
import com.sap.cds.ql.CQL;
import com.sap.cds.ql.Delete;
import com.sap.cds.services.ServiceException;
import com.sap.cds.services.persistence.PersistenceService;
import com.sap.cds.services.utils.CdsErrorStatuses;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;

@SpringBootTest
class CatalogServiceTest {

  @Autowired private CatalogService catalogService;

  @Autowired private PersistenceService db;

  @AfterEach
  void cleanup() {
    db.run(Delete.from(REVIEWS));
  }

  @Test
  @WithMockUser(username = "user")
  void createReviewHandler() {
    Stream<Reviews> bookReviews =
        Stream.of(
            createReview(
                "f846b0b9-01d4-4f6d-82a4-d79204f62278", 1, "quite bad", "disappointing..."),
            createReview(
                "aebdfc8a-0dfa-4468-bd36-48aabd65e663", 5, "great read", "just amazing..."));

    bookReviews.forEach(bookReview -> {
      Books_ ref = CQL.entity(BOOKS).filter(b -> b.ID().eq(bookReview.getBookId()));
      Reviews result =
          catalogService.addReview(
              ref, bookReview.getRating(), bookReview.getTitle(), bookReview.getText());

      assertEquals(bookReview.getBookId(), result.getBookId());
      assertEquals(bookReview.getRating(), result.getRating());
      assertEquals(bookReview.getTitle(), result.getTitle());
      assertEquals(bookReview.getText(), result.getText());
    });
  }

  @Test
  @WithMockUser(username = "user")
  void addReviewWithInvalidRating() {
    Stream<Reviews> bookReviews =
        Stream.of(
            // lt 1 is invalid
            createReview(
                "f846b0b9-01d4-4f6d-82a4-d79204f62278", 0, "quite bad", "disappointing..."),
            // gt 5 is invalid
            createReview(
                "9b084139-0b1e-43b6-b12a-7b3669d75f02", 6, "great read", "just amazing..."));

    String message = "Valid rating range needs to be within 1 and 5";

    bookReviews.forEach(bookReview -> {
      Books_ ref = CQL.entity(BOOKS).filter(b -> b.ID().eq(bookReview.getBookId()));
      assertThrows(
          ServiceException.class,
          () ->
              catalogService.addReview(
                  ref, bookReview.getRating(), bookReview.getTitle(), bookReview.getText()),
          message);
    });
  }

  @Test
  @WithMockUser(username = "user")
  void addReviewForNonExistingBook() {

    String nonExistingBookId = "non-existing";
    String exMessage1 = "You have to specify the book to review";
    String exMessage2 =
        "A book with the specified ID '%s' does not exist".formatted(nonExistingBookId);

    Stream<BookReviewTestFixture> testCases =
        Stream.of(
            // no book provided
            new BookReviewTestFixture(
                createReview(null, 1, "quite bad", "disappointing..."), exMessage1),
            // invalid book id
            new BookReviewTestFixture(
                createReview(nonExistingBookId, 5, "great read", "just amazing..."), exMessage2));

    testCases.forEach(testCase -> {
      Books_ ref = CQL.entity(BOOKS).filter(b -> b.ID().eq(testCase.review.getBookId()));
      assertThrows(
          ServiceException.class,
          () ->
              catalogService.addReview(
                  ref,
                  testCase.review.getRating(),
                  testCase.review.getTitle(),
                  testCase.review.getText()),
          testCase.exceptionMessage);
    });
  }

  @Test
  @WithMockUser(username = "user")
  void addReviewSameBookMoreThanOnceBySameUser() {

    String bookId = "4a519e61-3c3a-4bd9-ab12-d7e0c5329933";
    Books_ ref = CQL.entity(BOOKS).filter(b -> b.ID().eq(bookId));

    assertDoesNotThrow(() -> catalogService.addReview(ref, 1, "quite bad", "disappointing..."));
    assertThrows(
        ServiceException.class,
        () -> catalogService.addReview(ref, 5, "great read", "just amazing..."),
        "User not allowed to add more than one review for a given book");

    String anotherBookId = "9b084139-0b1e-43b6-b12a-7b3669d75f02";
    Books_ anotherRef = CQL.entity(BOOKS).filter(b -> b.ID().eq(anotherBookId));

    assertDoesNotThrow(
        () -> catalogService.addReview(anotherRef, 4, "very good", "entertaining..."));
  }

  @Test
  @WithMockUser(username = "user")
  void submitOrder_checksQuantity_positive() {
    assertDoesNotThrow(() -> {
      catalogService.submitOrder("4a519e61-3c3a-4bd9-ab12-d7e0c5329933", 1);
    });
  }

  @ParameterizedTest
  @WithMockUser(username = "user")
  @ValueSource(ints = {0, -999})
  void submitOrder_checksQuantity_negative(int quantity) {
    assertEquals(
        CdsErrorStatuses.VALUE_OUT_OF_RANGE.getCodeString(),
        assertThrows(
                ServiceException.class,
                () -> {
                  catalogService.submitOrder("4a519e61-3c3a-4bd9-ab12-d7e0c5329933", quantity);
                })
            .getErrorStatus()
            .getCodeString());
  }

  @Test
  @WithMockUser(username = "user")
  void submitOrderWithoutQuantity() {
    ServiceException exception =
        assertThrows(
            ServiceException.class,
            () -> catalogService.submitOrder("4a519e61-3c3a-4bd9-ab12-d7e0c5329933", null));
    assertEquals(
        CdsErrorStatuses.MISSING_VALUE.getCodeString(), exception.getErrorStatus().getCodeString());
  }

  private Reviews createReview(String bookId, Integer rating, String title, String text) {
    Reviews review = Reviews.create();
    review.setBookId(bookId);
    review.setRating(rating);
    review.setTitle(title);
    review.setText(text);
    return review;
  }

  /*
   * Holder class for a book review test case.
   */
  private class BookReviewTestFixture {
    Reviews review;
    String exceptionMessage;

    BookReviewTestFixture(Reviews review, String exceptionMessage) {
      this.review = review;
      this.exceptionMessage = exceptionMessage;
    }
  }
}
