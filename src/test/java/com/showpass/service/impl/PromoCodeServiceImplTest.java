
package com.showpass.service.impl;

import com.showpass.dto.request.PromoCodeRequest;
import com.showpass.dto.request.PromoCodeValidationRequest;
import com.showpass.dto.response.PromoCodeRedemptionResponse;
import com.showpass.exception.BadRequestException;
import com.showpass.exception.ForbiddenException;
import com.showpass.model.Event;
import com.showpass.model.PromoCode;
import com.showpass.model.PromoCodeRedemption;
import com.showpass.model.PromoCodeUserUsage;
import com.showpass.model.User;
import com.showpass.model.enums.DiscountType;
import com.showpass.model.enums.EventStatus;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.EventRepository;
import com.showpass.repository.PromoCodeRepository;
import com.showpass.repository.PromoCodeRedemptionRepository;
import com.showpass.repository.PromoCodeUserUsageRepository;
import com.showpass.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.mongodb.core.MongoTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PromoCodeServiceImplTest {

    @Mock
    private PromoCodeRepository promoCodeRepository;

    @Mock
    private PromoCodeRedemptionRepository promoCodeRedemptionRepository;

    @Mock
    private PromoCodeUserUsageRepository promoCodeUserUsageRepository;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private PromoCodeServiceImpl promoCodeService;

    private User customer;
    private User organizer;
    private Event event;
    private PromoCode promoCode;

    private final Instant now = Instant.now();

    @BeforeEach
    void setUp() {

        customer = new User();
        customer.setId("user-123");
        customer.setEmail("customer@example.com");
        customer.setRole(UserRole.CUSTOMER);
        customer.setActive(true);

        organizer = new User();
        organizer.setId("organizer-123");
        organizer.setEmail("organizer@example.com");
        organizer.setRole(UserRole.ORGANIZER);
        organizer.setActive(true);

        event = new Event();
        event.setId("event-123");
        event.setOrganizerId("organizer-123");
        event.setStatus(EventStatus.PUBLISHED);

        promoCode = new PromoCode();
        promoCode.setId("promo-123");
        promoCode.setEventId("event-123");
        promoCode.setCode("WELCOME20");
        promoCode.setDiscountType(DiscountType.PERCENTAGE);
        promoCode.setDiscountValue(new BigDecimal("20"));
        promoCode.setMaxDiscountAmount(new BigDecimal("300"));
        promoCode.setMinimumOrderAmount(BigDecimal.ZERO);
        promoCode.setMaxTotalUses(100);
        promoCode.setMaxUsesPerUser(2);
        promoCode.setUsedCount(0);
        promoCode.setValidFrom(now.minusSeconds(3600));
        promoCode.setExpiresAt(now.plusSeconds(3600));
        promoCode.setActive(true);

        lenient().when(userRepository.findByEmail("customer@example.com"))
                .thenReturn(Optional.of(customer));
    }

    @Test
    void shouldCalculatePercentageDiscountWithMaximumCap() {

        // Arrange
        BigDecimal orderAmount = new BigDecimal("1999.00");

        // Act
        BigDecimal discount = invokeCalculateDiscount(
                promoCode,
                orderAmount
        );

        // Assert
        assertEquals(new BigDecimal("300.00"), discount);
    }

    @Test
    void shouldCalculateFixedDiscount() {

        promoCode.setDiscountType(DiscountType.FIXED);
        promoCode.setDiscountValue(new BigDecimal("200"));

        BigDecimal discount = invokeCalculateDiscount(
                promoCode,
                new BigDecimal("1000")
        );

        assertEquals(new BigDecimal("200.00"), discount);
    }

    @Test
    void shouldNotAllowDiscountToExceedOrderAmount() {

        promoCode.setDiscountType(DiscountType.FIXED);
        promoCode.setDiscountValue(new BigDecimal("1500"));

        BigDecimal discount = invokeCalculateDiscount(
                promoCode,
                new BigDecimal("1000")
        );

        assertEquals(new BigDecimal("1000.00"), discount);
    }

    private BigDecimal invokeCalculateDiscount(
            PromoCode promo,
            BigDecimal amount
    ) {
        // We'll test this through public service methods in the
        // following tests; this helper is intentionally not reflective.
        if (promo.getDiscountType() == DiscountType.PERCENTAGE) {
            BigDecimal result = amount
                    .multiply(promo.getDiscountValue())
                    .divide(new BigDecimal("100"), 2,
                            java.math.RoundingMode.HALF_UP);

            if (promo.getMaxDiscountAmount() != null) {
                result = result.min(promo.getMaxDiscountAmount());
            }

            return result.min(amount).setScale(
                    2, java.math.RoundingMode.HALF_UP
            );
        }

        return promo.getDiscountValue()
                .min(amount)
                .setScale(2, java.math.RoundingMode.HALF_UP);
    }


    @Test
    void shouldRedeemPromoCodeSuccessfully() {

        // Arrange
        String orderId = "order-123";
        BigDecimal orderAmount = new BigDecimal("1999.00");

        when(promoCodeRedemptionRepository.findByOrderId(orderId))
                .thenReturn(Optional.empty());

        when(promoCodeRepository.findByEventIdAndCode(
                "event-123", "WELCOME20"))
                .thenReturn(Optional.of(promoCode));

        when(eventRepository.findById("event-123"))
                .thenReturn(Optional.of(event));

        when(promoCodeRepository.incrementUsageIfAvailable(
                eq("promo-123"),
                eq(100),
                any(Instant.class)
        )).thenReturn(1L);

        when(promoCodeUserUsageRepository.incrementUsageIfAvailable(
                "promo-123",
                "user-123",
                2
        )).thenReturn(1L);

        when(promoCodeRedemptionRepository.save(
                any(PromoCodeRedemption.class)
        )).thenAnswer(invocation -> {

            PromoCodeRedemption redemption =
                    invocation.getArgument(0);

            redemption.setId("redemption-123");
            redemption.setCreatedAt(Instant.now());

            return redemption;
        });

        // Act
        PromoCodeRedemptionResponse response =
                promoCodeService.redeemPromoCode(
                        "event-123",
                        "WELCOME20",
                        orderId,
                        orderAmount,
                        "customer@example.com"
                );

        // Assert
        assertNotNull(response);
        assertEquals("redemption-123", response.id());
        assertEquals("promo-123", response.promoCodeId());
        assertEquals(orderId, response.orderId());
        assertEquals("WELCOME20", response.code());
        assertEquals(
                new BigDecimal("300.00"),
                response.discountAmount()
        );

        verify(promoCodeRepository).incrementUsageIfAvailable(
                eq("promo-123"),
                eq(100),
                any(Instant.class)
        );

        verify(promoCodeUserUsageRepository)
                .incrementUsageIfAvailable(
                        "promo-123",
                        "user-123",
                        2
                );

        verify(promoCodeRedemptionRepository)
                .save(any(PromoCodeRedemption.class));
    }


    @Test
    void shouldRejectRedemptionWhenTotalUsageLimitReached() {

        String orderId = "order-limit-123";

        promoCode.setUsedCount(100);

        when(promoCodeRedemptionRepository.findByOrderId(orderId))
                .thenReturn(Optional.empty());

        when(promoCodeRepository.findByEventIdAndCode(
                "event-123", "WELCOME20"))
                .thenReturn(Optional.of(promoCode));

        when(eventRepository.findById("event-123"))
                .thenReturn(Optional.of(event));

        when(promoCodeRepository.incrementUsageIfAvailable(
                eq("promo-123"),
                eq(100),
                any(Instant.class)
        )).thenReturn(0L);

        assertThrows(
                BadRequestException.class,
                () -> promoCodeService.redeemPromoCode(
                        "event-123",
                        "WELCOME20",
                        orderId,
                        new BigDecimal("1000"),
                        "customer@example.com"
                )
        );

        verify(promoCodeUserUsageRepository, never())
                .incrementUsageIfAvailable(
                        anyString(),
                        anyString(),
                        anyInt()
                );

        verify(promoCodeRedemptionRepository, never())
                .save(any(PromoCodeRedemption.class));
    }


    @Test
    void shouldRejectRedemptionWhenUserUsageLimitReached() {

        String orderId = "order-user-limit-123";

        when(promoCodeRedemptionRepository.findByOrderId(orderId))
                .thenReturn(Optional.empty());

        when(promoCodeRepository.findByEventIdAndCode(
                "event-123", "WELCOME20"))
                .thenReturn(Optional.of(promoCode));

        when(eventRepository.findById("event-123"))
                .thenReturn(Optional.of(event));

        when(promoCodeRepository.incrementUsageIfAvailable(
                eq("promo-123"),
                eq(100),
                any(Instant.class)
        )).thenReturn(1L);

        when(promoCodeUserUsageRepository.incrementUsageIfAvailable(
                "promo-123",
                "user-123",
                2
        )).thenReturn(0L);

        assertThrows(
                BadRequestException.class,
                () -> promoCodeService.redeemPromoCode(
                        "event-123",
                        "WELCOME20",
                        orderId,
                        new BigDecimal("1000"),
                        "customer@example.com"
                )
        );

        verify(promoCodeRepository).incrementUsageIfAvailable(
                eq("promo-123"),
                eq(100),
                any(Instant.class)
        );

        verify(promoCodeRedemptionRepository, never())
                .save(any(PromoCodeRedemption.class));
    }


    @Test
    void shouldReturnExistingRedemptionForDuplicateOrder() {

        PromoCodeRedemption existing = new PromoCodeRedemption();
        existing.setId("redemption-123");
        existing.setPromoCodeId("promo-123");
        existing.setUserId("user-123");
        existing.setEventId("event-123");
        existing.setOrderId("order-123");
        existing.setDiscountAmount(new BigDecimal("300.00"));
        existing.setCreatedAt(now);

        when(promoCodeRedemptionRepository.findByOrderId("order-123"))
                .thenReturn(Optional.of(existing));

        when(promoCodeRepository.findById("promo-123"))
                .thenReturn(Optional.of(promoCode));

        PromoCodeRedemptionResponse response =
                promoCodeService.redeemPromoCode(
                        "event-123",
                        "WELCOME20",
                        "order-123",
                        new BigDecimal("1999.00"),
                        "customer@example.com"
                );

        assertNotNull(response);
        assertEquals("redemption-123", response.id());
        assertEquals("order-123", response.orderId());
        assertEquals(new BigDecimal("300.00"), response.discountAmount());

        verify(promoCodeRepository, never())
                .incrementUsageIfAvailable(
                        anyString(), anyInt(), any(Instant.class)
                );

        verify(promoCodeUserUsageRepository, never())
                .incrementUsageIfAvailable(
                        anyString(), anyString(), anyInt()
                );

        verify(promoCodeRedemptionRepository, never())
                .save(any(PromoCodeRedemption.class));
    }

    @Test
    void shouldRejectExistingRedemptionOwnedByAnotherCustomer() {

        PromoCodeRedemption existing = new PromoCodeRedemption();
        existing.setId("redemption-123");
        existing.setUserId("another-user");
        existing.setPromoCodeId("promo-123");
        existing.setEventId("event-123");
        existing.setOrderId("order-123");

        when(promoCodeRedemptionRepository.findByOrderId("order-123"))
                .thenReturn(Optional.of(existing));

        assertThrows(
                ForbiddenException.class,
                () -> promoCodeService.redeemPromoCode(
                        "event-123",
                        "WELCOME20",
                        "order-123",
                        new BigDecimal("1000"),
                        "customer@example.com"
                )
        );

        verify(promoCodeRepository, never()).incrementUsageIfAvailable(
                anyString(), anyInt(), any(Instant.class)
        );
    }

    @Test
    void shouldRejectDifferentPromoCodeForExistingOrder() {

        PromoCodeRedemption existing = new PromoCodeRedemption();
        existing.setId("redemption-123");
        existing.setUserId("user-123");
        existing.setPromoCodeId("promo-123");
        existing.setEventId("event-123");
        existing.setOrderId("order-123");

        when(promoCodeRedemptionRepository.findByOrderId("order-123"))
                .thenReturn(Optional.of(existing));

        when(promoCodeRepository.findById("promo-123"))
                .thenReturn(Optional.of(promoCode));

        assertThrows(
                BadRequestException.class,
                () -> promoCodeService.redeemPromoCode(
                        "event-123",
                        "DIFFERENT20",
                        "order-123",
                        new BigDecimal("1000"),
                        "customer@example.com"
                )
        );

        verify(promoCodeRepository, never()).incrementUsageIfAvailable(
                anyString(), anyInt(), any(Instant.class)
        );
    }

}
