package my.bookshop;

import static cds.gen.adminservice.AdminService_.AUTHORS;
import static cds.gen.adminservice.AdminService_.ORDERS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import cds.gen.adminservice.*;
import com.sap.cds.Result;
import com.sap.cds.ql.CQL;
import com.sap.cds.ql.Insert;
import com.sap.cds.services.ServiceException;
import com.sap.cds.services.utils.CdsErrorStatuses;
import java.math.BigDecimal;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;

@SpringBootTest
class AdminServiceTest {

  @Autowired private AdminService.Draft adminService;

  @Test
  @WithMockUser(username = "admin")
  void addToOrderWithoutQuantity() {
    ServiceException exception =
        assertThrows(
            ServiceException.class,
            () ->
                adminService.addToOrder(
                    CQL.entity(Books_.class)
                        .filter(b -> b.ID().eq("4a519e61-3c3a-4bd9-ab12-d7e0c5329933")),
                    "00000000-0000-0000-0000-000000000000",
                    null));
    assertEquals(
        CdsErrorStatuses.MISSING_VALUE.getCodeString(), exception.getErrorStatus().getCodeString());
  }

  @Test
  @WithMockUser(username = "admin")
  void addToOrderWithoutOrderId() {
    ServiceException exception =
        assertThrows(
            ServiceException.class,
            () ->
                adminService.addToOrder(
                    CQL.entity(Books_.class)
                        .filter(b -> b.ID().eq("4a519e61-3c3a-4bd9-ab12-d7e0c5329933")),
                    null,
                    1));
    assertEquals(
        CdsErrorStatuses.MISSING_VALUE.getCodeString(), exception.getErrorStatus().getCodeString());
  }

  @ParameterizedTest
  @ValueSource(ints = {0, -999})
  @WithMockUser(username = "admin")
  void addToOrderWithInvalidQuantity(int quantity) {
    assertEquals(
        CdsErrorStatuses.VALUE_OUT_OF_RANGE.getCodeString(),
        assertThrows(
                ServiceException.class,
                () ->
                    adminService.addToOrder(
                        CQL.entity(Books_.class)
                            .filter(b -> b.ID().eq("4a519e61-3c3a-4bd9-ab12-d7e0c5329933")),
                        // A missing order ensures argument validation runs before the action
                        // handler's lookup.
                        "00000000-0000-0000-0000-000000000000",
                        quantity))
            .getErrorStatus()
            .getCodeString());
  }

  @Test
  @WithMockUser(username = "user")
  void unauthorizedAccess() {
    assertThrows(
        ServiceException.class,
        () -> {
          adminService.newDraft(Insert.into(AUTHORS).entry(Collections.emptyMap()));
        });
  }

  @Test
  @WithMockUser(username = "admin")
  void invalidAuthorName() {
    assertThrows(
        ServiceException.class,
        () -> {
          Authors author = Authors.create();
          author.setName("little Joey");
          adminService.run(Insert.into(AUTHORS).entry(author));
        });
  }

  @Test
  @WithMockUser(username = "admin")
  void validAuthorName() {
    Authors author = Authors.create();
    author.setName("Big Joey");
    Result result = adminService.run(Insert.into(AUTHORS).entry(author));
    assertEquals(1, result.rowCount());
  }

  @Test
  @WithMockUser(username = "admin")
  void createOrderWithoutBook() {
    Orders order = Orders.create();
    order.setOrderNo("324");
    order.setShippingAddressId("100");
    OrderItems item = OrderItems.create();
    item.setQuantity(1);
    item.setAmount(BigDecimal.valueOf(12.12));
    order.setItems(Collections.singletonList(item));

    // Runtime ensures that book is present in the order item, when it is created.
    ServiceException exception =
        assertThrows(
            ServiceException.class, () -> adminService.run(Insert.into(ORDERS).entry(order)));
    assertEquals(
        CdsErrorStatuses.VALUE_REQUIRED.getCodeString(),
        exception.getErrorStatus().getCodeString());
  }

  @Test
  @WithMockUser(username = "admin")
  void createOrderWithNonExistingBook() {
    Orders order = Orders.create();
    order.setOrderNo("324");
    order.setShippingAddressId("100");
    OrderItems item = OrderItems.create();
    item.setQuantity(1);
    item.setAmount(BigDecimal.valueOf(12.12));
    item.setBookId("4a519e61-3c3a-4bd9-ab12-d7e0c5ddaabb");
    order.setItems(Collections.singletonList(item));

    // Runtime ensures that book exists when order item is created.
    ServiceException exception =
        assertThrows(
            ServiceException.class, () -> adminService.run(Insert.into(ORDERS).entry(order)));
    assertEquals(
        CdsErrorStatuses.TARGET_ENTITY_MISSING.getCodeString(),
        exception.getErrorStatus().getCodeString());
  }
}
