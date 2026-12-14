package com.stockflow;

import com.stockflow.auth.PasswordRecovery;
import com.stockflow.catalog.ProductService;
import com.stockflow.catalog.dto.ProductRequest;
import com.stockflow.orders.OrderService;
import com.stockflow.orders.dto.OrderResponse;
import com.stockflow.orders.entity.OrderStatus;
import com.stockflow.payments.dto.DummyPaymentOutcome;
import com.stockflow.payments.entity.PaymentMethod;
import com.stockflow.payments.entity.PaymentStatus;
import com.stockflow.security.AuthenticatedUser;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties={"stockflow.mail.enabled=false","stockflow.mail.scheduler-enabled=false","spring.jpa.show-sql=false","app.email-verification.expose-token=true",
        "app.security.jwt.secret=local-integration-test-secret-for-stockflow-only"})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StockflowBackendApplicationTests {
    private static final String SCHEMA = "stockflow_it_" + UUID.randomUUID().toString().replace("-","");
    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> "jdbc:mysql://localhost:3306/"+SCHEMA+"?createDatabaseIfNotExist=true");
    }
    @Autowired JdbcTemplate db;
    @Autowired OrderService orders;
    @Autowired ProductService products;
    @Autowired com.stockflow.catalog.CategoryService categories;
    @Autowired PasswordRecovery recovery;
    @Autowired com.stockflow.security.JwtTokenService jwt;
    @Autowired WebApplicationContext application;
    MockMvc http;
    AuthenticatedUser buyer, seller;
    long address, category;

    @BeforeAll void setup() {
        http=MockMvcBuilders.webAppContextSetup(application).apply(springSecurity()).build();
        assertEquals(SCHEMA,db.queryForObject("select database()",String.class));
        buyer = user("customer");
        seller = user("seller");
        db.update("""
            INSERT INTO addresses(user_id,full_name,phone,line1,city,state,postal_code,country)
            VALUES(?,'Customer','1234567890','Test street','Pune','MH','411001','India')
            """,buyer.id());
        address=db.queryForObject("SELECT id FROM addresses WHERE user_id=?",Long.class,buyer.id());
        category=db.queryForObject("SELECT MIN(id) FROM categories",Long.class);
    }
    @AfterAll void cleanUp() {
        if (SCHEMA.matches("stockflow_it_[a-f0-9]{32}") && SCHEMA.equals(db.queryForObject("SELECT DATABASE()",String.class))) {
            db.execute("DROP DATABASE "+SCHEMA);
        }
    }
    AuthenticatedUser user(String name) {
        String email=name+"@example.test";
        db.update("INSERT INTO users(first_name,last_name,email,password_hash,seller_approved) VALUES(?,?,?,'unused',true)",name,"Test",email);
        return new AuthenticatedUser(db.queryForObject("SELECT id FROM users WHERE email=?",Long.class,email),email,List.of());
    }
    long product(int stock) {
        return products.create(seller,new ProductRequest(category,UUID.randomUUID().toString(),"Test product","",
                BigDecimal.TEN,stock,true,BigDecimal.valueOf(15))).id();
    }
    OrderResponse pay(long id) {
        return orders.processDummyPayment(buyer,id,DummyPaymentOutcome.SUCCESS,PaymentMethod.UPI);
    }

    @Test void twoBuyersCompetingForLastUnitReserveExactlyOne() throws Exception {
        long id=product(1);
        var other=user("other");
        db.update("INSERT INTO addresses(user_id,full_name,phone,line1,city,state,postal_code) VALUES(?,'Other','123','Test','Pune','MH','411001')",other.id());
        long otherAddress=db.queryForObject("SELECT id FROM addresses WHERE user_id=?",Long.class,other.id());
        var start=new CyclicBarrier(2);
        try (var pool=Executors.newFixedThreadPool(2)) {
            var first=pool.submit(()->attempt(start,buyer,address,id));
            var second=pool.submit(()->attempt(start,other,otherAddress,id));
            assertEquals(1,first.get(15,TimeUnit.SECONDS)+second.get(15,TimeUnit.SECONDS));
        }
        assertEquals(0,products.getActiveProduct(id).availableQuantity());
    }
    int attempt(CyclicBarrier start,AuthenticatedUser customer,long shipTo,long id) throws Exception {
        start.await(5,TimeUnit.SECONDS);
        try { orders.buyNow(customer,id,1,shipTo); return 1; }
        catch(ResponseStatusException e) { assertEquals(409,e.getStatusCode().value()); return 0; }
    }

    @Test void paymentRetryAndCancellationPreserveStock() {
        long id=product(2);
        long order=orders.buyNow(buyer,id,2,address).id();
        var receipt=pay(order);
        assertEquals(PaymentStatus.PAID,receipt.paymentStatus());
        assertEquals(receipt.paymentReference(),pay(order).paymentReference());
        assertEquals(PaymentStatus.REFUNDED,orders.cancelCustomerOrder(buyer,order).paymentStatus());
        assertEquals(2,products.getActiveProduct(id).availableQuantity());
    }
    @Test void failedPaymentReleasesReservationOnce() {
        long id=product(1);
        long order=orders.buyNow(buyer,id,1,address).id();
        var failed=orders.processDummyPayment(buyer,order,DummyPaymentOutcome.FAILURE,PaymentMethod.CARD);
        assertEquals(OrderStatus.CANCELLED,failed.status());
        assertEquals(failed.paymentReference(),pay(order).paymentReference());
        assertEquals(1,products.getActiveProduct(id).availableQuantity());
    }
    @Test void partialShipmentAndRepeatedUpdateConsumeOnlyOutstandingStock() {
        long id=product(3);
        long order=orders.buyNow(buyer,id,3,address).id();
        pay(order);
        orders.updateSellerStatus(seller,order,OrderStatus.CONFIRMED);
        orders.updateSellerStatus(seller,order,OrderStatus.PROCESSING);
        orders.shipItem(seller,order,id,1);
        orders.shipItem(seller,order,id,1);
        assertEquals(2,products.getActiveProduct(id).quantityReserved());
        assertEquals(OrderStatus.SHIPPED,orders.shipItem(seller,order,id,3).status());
        assertEquals(OrderStatus.SHIPPED,orders.shipItem(seller,order,id,3).status());
        assertEquals(0,products.getActiveProduct(id).quantityOnHand());
        assertEquals(OrderStatus.DELIVERED,orders.updateSellerStatus(seller,order,OrderStatus.DELIVERED).status());
    }

    String bearer(AuthenticatedUser user,String role) {
        long version=db.queryForObject("SELECT credentials_version FROM users WHERE id=?",Long.class,user.id());
        return "Bearer "+jwt.createAccessToken(new AuthenticatedUser(user.id(),user.email(),List.of("ROLE_"+role),version));
    }

    @Test void reportsAndNotificationsEnforceRoleAndOwnership() throws Exception {
        String customer=bearer(buyer,"CUSTOMER");
        String merchant=bearer(seller,"SELLER");
        var admin=user("admin");
        String administrator=bearer(admin,"ADMIN");
        long id=product(1);
        var order=orders.buyNow(buyer,id,1,address);
        pay(order.id());
        http.perform(get("/api/admin/reports").header("Authorization",customer)).andExpect(status().isForbidden());
        http.perform(get("/api/admin/reports").header("Authorization",administrator)).andExpect(status().isOk())
                .andExpect(jsonPath("$.revenue").isNumber()).andExpect(jsonPath("$.sales").isArray());
        for (String section:List.of("inventory","low-stock","listings","orders","payments","users")) {
            http.perform(get("/api/admin/reports/"+section).header("Authorization",administrator)).andExpect(status().isOk());
        }
        http.perform(patch("/api/admin/products/"+id+"/inventory").header("Authorization",administrator)
                .contentType("application/json").content("{\"quantityOnHand\":7}")).andExpect(status().isOk());
        assertEquals(7,products.getActiveProduct(id).quantityOnHand());
        http.perform(get("/api/seller/reports/inventory").header("Authorization",merchant)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].onHand").isNumber());
        http.perform(get("/api/seller/reports/inventory").header("Authorization",bearer(admin,"SELLER")))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        http.perform(get("/api/users/me/notifications").header("Authorization",customer))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].subject").value("Payment received"));
        http.perform(get("/api/orders/"+order.id()).header("Authorization",bearer(admin,"CUSTOMER"))).andExpect(status().isNotFound());
        http.perform(patch("/api/seller/orders/"+order.id()+"/status").header("Authorization",merchant)
                .contentType("application/json").content("{\"status\":\"UNKNOWN\"}")).andExpect(status().isBadRequest());
    }

    @Test void catalogFilterDiscountAndArchivedListingsWorkThroughApi() throws Exception {
        String merchant=bearer(seller,"SELLER");
        long id=products.create(seller,new ProductRequest(category,"Sku # / 123","Price test item","",
                new BigDecimal("8.99"),2,true,BigDecimal.TEN)).id();
        http.perform(get("/api/catalog/products").param("search","Price test item").param("min","8").param("max","9")
                .param("categoryId",Long.toString(category)).param("inStock","true").param("sort","price,asc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].listPrice").value(10));
        http.perform(delete("/api/seller/products/"+id).header("Authorization",merchant)).andExpect(status().isNoContent());
        http.perform(get("/api/catalog/products/"+id)).andExpect(status().isNotFound());
    }

    @Test void addToBagAccumulatesAndCheckoutSplitsBySeller() throws Exception {
        var alternate=user("second-seller");
        long first=product(3);
        long second=products.create(alternate,new ProductRequest(category,"second-SKU","Second product","",
                BigDecimal.TEN,1,true,null)).id();
        String customer=bearer(buyer,"CUSTOMER");
        for(long id:List.of(first,first,second)) {
            http.perform(post("/api/cart/items/"+id).header("Authorization",customer)
                    .contentType("application/json").content("{\"quantity\":1}")).andExpect(status().isOk());
        }
        var split=orders.checkout(buyer,address);
        assertEquals(2,split.size());
        assertEquals(3,split.stream().flatMap(o->o.items().stream()).mapToInt(i->i.quantity()).sum());
        assertEquals(1,products.getActiveProduct(first).availableQuantity());
    }

    @Test void deletionMovesListingsToGeneralThenSellersMoveOnlyTheirOwn() throws Exception {
        var source = categories.create(new com.stockflow.catalog.dto.CategoryRequest("Old category","",true,null));
        var child = categories.create(new com.stockflow.catalog.dto.CategoryRequest("Child","",true,source.id()));
        var other = user("other-store");
        long one = products.create(seller,new ProductRequest(source.id(),"move-1","First","",BigDecimal.TEN,2,true,null)).id();
        long two = products.create(other,new ProductRequest(source.id(),"move-2","Second","",BigDecimal.TEN,1,true,null)).id();
        var order = orders.buyNow(buyer,one,1,address);
        String route="/api/admin/categories/"+source.id();
        String merchant=bearer(seller,"SELLER");
        String admin=bearer(user("category-admin"),"ADMIN");
        http.perform(delete(route).header("Authorization",merchant)).andExpect(status().isForbidden());
        http.perform(delete(route).header("Authorization",admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.movedProducts").value(2)).andExpect(jsonPath("$.promotedCategories").value(1));
        var landing = products.getActiveProduct(one);
        assertEquals("General",landing.categoryName());
        assertEquals(1,landing.quantityReserved());
        assertEquals(one,orders.customerOrder(buyer,order.id()).items().getFirst().productId());
        assertNull(categories.allCategories().stream().filter(c->c.id().equals(child.id())).findFirst().orElseThrow().parentId());
        http.perform(delete("/api/admin/categories/"+landing.categoryId()).header("Authorization",admin))
                .andExpect(status().isConflict());
        String move = """
            {"sourceId":%d,"targetId":%d,"allInCategory":true}
            """.formatted(landing.categoryId(),category);
        http.perform(patch("/api/seller/products/category").header("Authorization",merchant)
                .contentType("application/json").content(move)).andExpect(status().isOk()).andExpect(content().string("1"));
        assertEquals(category,products.getActiveProduct(one).categoryId());
        assertEquals("General",products.getActiveProduct(two).categoryName());
        assertThrows(ResponseStatusException.class,()->products.recategorize(seller,landing.categoryId(),category,two));
        assertEquals(1,products.recategorize(other,landing.categoryId(),category,two));
        http.perform(delete("/api/admin/categories/"+child.id()).header("Authorization",admin)).andExpect(status().isOk());
        assertEquals(1,categories.activeCategories().stream().filter(c->c.name().equals("General")).count());
    }

    @Test void expiredVerificationCanBeRenewedOnlyWithValidCredentials() throws Exception {
        var account = user("unverified");
        var encoder = application.getBean(org.springframework.security.crypto.password.PasswordEncoder.class);
        db.update("UPDATE users SET email_verified=false,password_hash=? WHERE id=?",encoder.encode("test-password"),account.id());
        String credentials = """
            {"email":"unverified@example.test","password":"test-password"}
            """;
        var route = "/api/auth/renew-verification";
        http.perform(post(route).contentType("application/json").content(credentials.replace("test-password","incorrect")))
                .andExpect(status().isUnauthorized());
        http.perform(post(route).contentType("application/json").content(credentials))
                .andExpect(status().isOk()).andExpect(jsonPath("$.verificationToken").isString());
    }

    @Test void emailDeliveryRetriesAndUsesTheAccountRecipient() throws Exception {
        var account=user("mail-recipient");
        var mail=new com.stockflow.auth.AccountMail(db,true,true,"https://stockflow.example");
        assertFalse(mail.localTokens());
        mail.queue(account.id(),account.email(),"RESET","test-reset",java.time.LocalDateTime.now().plusMinutes(30));
        var sender=org.mockito.Mockito.mock(org.springframework.mail.javamail.JavaMailSender.class);
        var session=jakarta.mail.Session.getInstance(new java.util.Properties());
        org.mockito.Mockito.when(sender.createMimeMessage()).thenAnswer(i->new jakarta.mail.internet.MimeMessage(session));
        var delivery=new com.stockflow.auth.AccountMailDelivery(db,sender,true,"sender@example.test");
        org.mockito.Mockito.doThrow(new org.springframework.mail.MailSendException("test failure"))
                .doNothing().when(sender).send(org.mockito.ArgumentMatchers.any(jakarta.mail.internet.MimeMessage.class));
        delivery.deliver();
        assertEquals(1,db.queryForObject("SELECT attempts FROM account_mail WHERE user_id=?",Integer.class,account.id()));
        db.update("UPDATE account_mail SET available_at=NOW() WHERE user_id=?",account.id());
        delivery.deliver();
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM account_mail WHERE user_id=?",Integer.class,account.id()));
        var captured=org.mockito.ArgumentCaptor.forClass(jakarta.mail.internet.MimeMessage.class);
        org.mockito.Mockito.verify(sender,org.mockito.Mockito.times(2)).send(captured.capture());
        assertEquals(account.email(),captured.getValue().getAllRecipients()[0].toString());
        var bytes=new java.io.ByteArrayOutputStream();
        captured.getValue().writeTo(bytes);
        assertTrue(bytes.toString(java.nio.charset.StandardCharsets.UTF_8).contains("test-reset"));
        assertTrue(captured.getValue().getSubject().contains("Reset"));
    }

    @Test void registrationExplainsInvalidFieldsAndVerifiesBeforeLogin() throws Exception {
        String invalid = """
            {"firstName":"Test","lastName":"Customer","email":"register-test@example.test","password":"short","accountType":"CUSTOMER"}
            """;
        var rejected=http.perform(post("/api/auth/register").contentType("application/json").content(invalid))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.password").isString()).andReturn();
        assertFalse(rejected.getResponse().getContentAsString().contains("short"));
        String valid=invalid.replace("short","valid-test-password");
        var registration=http.perform(post("/api/auth/register").contentType("application/json").content(valid))
                .andExpect(status().isCreated()).andReturn();
        var json=application.getBean(tools.jackson.databind.ObjectMapper.class);
        String token=json.readTree(registration.getResponse().getContentAsString()).get("verificationToken").asText();
        String login=json.writeValueAsString(java.util.Map.of("email","register-test@example.test","password","valid-test-password"));
        http.perform(post("/api/auth/login").contentType("application/json").content(login)).andExpect(status().isForbidden());
        http.perform(post("/api/auth/verify-email").contentType("application/json")
                .content(json.writeValueAsString(java.util.Map.of("verificationToken",token)))).andExpect(status().isNoContent());
        http.perform(post("/api/auth/login").contentType("application/json").content(login)).andExpect(status().isOk());
    }

    @Test void recoveryLinkIsSingleUse() throws Exception {
        String oldToken=bearer(buyer,"CUSTOMER");
        recovery.forgot(new PasswordRecovery.Forgot(buyer.email()));
        var link=db.queryForObject("SELECT recovery_link FROM local_recovery_mail WHERE user_id=?",String.class,buyer.id());
        var request=new PasswordRecovery.Reset(link.split("#token=")[1],"example-test-password");
        recovery.reset(request);
        http.perform(get("/api/auth/me").header("Authorization",oldToken)).andExpect(status().isUnauthorized());
        assertThrows(ResponseStatusException.class,()->recovery.reset(request));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM local_recovery_mail WHERE user_id=?",Integer.class,buyer.id()));
    }
}
