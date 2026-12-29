package com.showpass.service.impl;

import com.showpass.dto.request.PromoCodeRequest;
import com.showpass.dto.request.PromoCodeValidationRequest;
import com.showpass.dto.response.PromoCodeRedemptionResponse;
import com.showpass.dto.response.PromoCodeResponse;
import com.showpass.dto.response.PromoCodeValidationResponse;
import com.showpass.model.*;
import com.showpass.model.enums.DiscountType;
import com.showpass.model.enums.EventStatus;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.*;
import com.showpass.service.PromoCodeService;
import com.showpass.exception.*;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class PromoCodeServiceImpl implements PromoCodeService {

    private final PromoCodeRepository promoCodeRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final PromoCodeUserUsageRepository promoCodeUserUsageRepository;
    private final MongoTemplate mongoTemplate;
    private final PromoCodeRedemptionRepository promoCodeRedemptionRepository;

    public PromoCodeServiceImpl(
            PromoCodeRepository promoCodeRepository,
            EventRepository eventRepository,
            UserRepository userRepository, PromoCodeUserUsageRepository promoCodeUserUsageRepository, MongoTemplate mongoTemplate, PromoCodeRedemptionRepository promoCodeRedemptionRepository
    ) {
        this.promoCodeRepository = promoCodeRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.promoCodeUserUsageRepository = promoCodeUserUsageRepository;
        this.mongoTemplate = mongoTemplate;
        this.promoCodeRedemptionRepository = promoCodeRedemptionRepository;
    }

    @Override
    public PromoCodeResponse createPromoCode(
            String eventId,
            PromoCodeRequest request,
            String organizerEmail
    ) {
        User organizer = userRepository.findByEmail(
                organizerEmail.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new ResourceNotFoundException("Organizer not found")
        );

        if (organizer.getRole() != UserRole.ORGANIZER) {
            throw new ForbiddenException(
                    "Only organizers can create promo codes"
            );
        }

        if (!organizer.isActive()) {
            throw new ForbiddenException("Account is inactive");
        }

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Event not found")
                );

        if (!event.getOrganizerId().equals(organizer.getId())) {
            throw new ForbiddenException(
                    "You cannot create promo codes for this event"
            );
        }

        if (event.getStatus() != com.showpass.model.enums.EventStatus.PUBLISHED) {
            throw new BadRequestException(
                    "Promo codes can only be created for published events"
            );
        }

        validatePromoRequest(request);

        String normalizedCode = request.code()
                .trim()
                .toUpperCase(Locale.ROOT);

        if (promoCodeRepository.existsByEventIdAndCode(
                eventId, normalizedCode
        )) {
            throw new BadRequestException(
                    "Promo code already exists for this event"
            );
        }

        PromoCode promoCode = new PromoCode();
        promoCode.setEventId(eventId);
        promoCode.setCode(normalizedCode);
        promoCode.setDiscountType(request.discountType());
        promoCode.setDiscountValue(request.discountValue());
        promoCode.setMaxDiscountAmount(request.maxDiscountAmount());
        promoCode.setMinimumOrderAmount(request.minimumOrderAmount());
        promoCode.setMaxTotalUses(request.maxTotalUses());
        promoCode.setMaxUsesPerUser(request.maxUsesPerUser());
        promoCode.setUsedCount(0);
        promoCode.setValidFrom(request.validFrom());
        promoCode.setExpiresAt(request.expiresAt());
        promoCode.setActive(true);

        try {
            return toResponse(promoCodeRepository.save(promoCode));
        } catch (DuplicateKeyException exception) {
            throw new BadRequestException(
                    "Promo code already exists for this event"
            );
        }
    }

    @Override
    public List<PromoCodeResponse> getPromoCodesByEvent(
            String eventId,
            String organizerEmail
    ) {
        User organizer = userRepository.findByEmail(
                organizerEmail.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new ResourceNotFoundException("Organizer not found")
        );

        if (!organizer.isActive()
                || organizer.getRole() != UserRole.ORGANIZER) {
            throw new ForbiddenException(
                    "Only active organizers can view promo codes"
            );
        }

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Event not found")
                );

        if (!event.getOrganizerId().equals(organizer.getId())) {
            throw new ForbiddenException(
                    "You cannot view promo codes for this event"
            );
        }

        return promoCodeRepository.findByEventId(eventId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public PromoCodeValidationResponse validatePromoCode(
            PromoCodeValidationRequest request,
            String userEmail
    ) {
        User user = userRepository.findByEmail(
                userEmail.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new ResourceNotFoundException("User not found")
        );

        if (!user.isActive()) {
            throw new ForbiddenException("Account is inactive");
        }

        String normalizedCode = request.code()
                .trim()
                .toUpperCase(Locale.ROOT);

        PromoCode promoCode = promoCodeRepository
                .findByEventIdAndCode(request.eventId(), normalizedCode)
                .orElseThrow(() ->
                        new BadRequestException("Invalid promo code")
                );

        Instant now = Instant.now();

        if (!promoCode.isActive()) {
            throw new BadRequestException("Promo code is inactive");
        }

        if (now.isBefore(promoCode.getValidFrom())) {
            throw new BadRequestException(
                    "Promo code is not active yet"
            );
        }

        if (!now.isBefore(promoCode.getExpiresAt())) {
            throw new BadRequestException("Promo code has expired");
        }

        if (promoCode.getUsedCount() >= promoCode.getMaxTotalUses()) {
            throw new BadRequestException(
                    "Promo code usage limit reached"
            );
        }

        if (request.orderAmount().compareTo(
                promoCode.getMinimumOrderAmount()) < 0) {
            throw new BadRequestException(
                    "Order amount does not meet minimum purchase requirement"
            );
        }

        long userUsage = promoCodeUserUsageRepository
                .findByPromoCodeIdAndUserId(promoCode.getId(), user.getId())
                .map(usage -> (long) usage.getUsedCount())
                .orElse(0L);

        if (userUsage >= promoCode.getMaxUsesPerUser()) {
            throw new BadRequestException(
                    "You have reached the usage limit for this promo code"
            );
        }

        Event event = eventRepository.findById(request.eventId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Event not found")
                );

        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new BadRequestException(
                    "Promo code is not available for this event"
            );
        }

        BigDecimal discount = calculateDiscount(
                promoCode,
                request.orderAmount()
        );

        BigDecimal finalAmount = request.orderAmount()
                .subtract(discount)
                .max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);

        return new PromoCodeValidationResponse(
                true,
                "Promo code applied successfully",
                promoCode.getCode(),
                request.orderAmount(),
                discount,
                finalAmount
        );
    }

    @Override
    @Transactional
    public PromoCodeRedemptionResponse redeemPromoCode(
            String eventId,
            String code,
            String orderId,
            BigDecimal orderAmount,
            String userEmail
    ) {
        User user = userRepository.findByEmail(
                userEmail.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new ResourceNotFoundException("User not found")
        );

        if (!user.isActive()) {
            throw new ForbiddenException("Account is inactive");
        }

        // Return the previous redemption if this is a retry.
        var existingRedemption =
                promoCodeRedemptionRepository.findByOrderId(orderId);

        if (existingRedemption.isPresent()) {

            PromoCodeRedemption redemption = existingRedemption.get();

            if (!redemption.getUserId().equals(user.getId())) {
                throw new ForbiddenException(
                        "This order belongs to another customer"
                );
            }

            String normalizedCode = code.trim().toUpperCase(Locale.ROOT);

            if (!redemption.getEventId().equals(eventId)) {
                throw new BadRequestException(
                        "This order already has a redemption for another event"
                );
            }

            PromoCode promo = promoCodeRepository.findById(
                    redemption.getPromoCodeId()
            ).orElseThrow(() ->
                    new ResourceNotFoundException("Promo code not found")
            );

            if (!promo.getEventId().equals(eventId)
                    || !promo.getCode().equals(normalizedCode)) {
                throw new BadRequestException(
                        "This order has already used a different promo code"
                );
            }

            return toRedemptionResponse(redemption, promo.getCode());
        }

        String normalizedCode = code.trim().toUpperCase(Locale.ROOT);

        PromoCode promoCode = promoCodeRepository
                .findByEventIdAndCode(eventId, normalizedCode)
                .orElseThrow(() ->
                        new BadRequestException("Invalid promo code")
                );

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Event not found")
                );

        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new BadRequestException("Event is not published");
        }

        Instant now = Instant.now();

        if (!promoCode.isActive()
                || now.isBefore(promoCode.getValidFrom())
                || !now.isBefore(promoCode.getExpiresAt())) {
            throw new BadRequestException(
                    "Promo code is not currently available"
            );
        }

        if (orderAmount.compareTo(promoCode.getMinimumOrderAmount()) < 0) {
            throw new BadRequestException(
                    "Order amount does not meet the minimum requirement"
            );
        }

        BigDecimal discount = calculateDiscount(promoCode, orderAmount);

        // 1. Atomically claim one total redemption.
        long totalClaimed = promoCodeRepository.incrementUsageIfAvailable(
                promoCode.getId(),
                promoCode.getMaxTotalUses(),
                now
        );

        if (totalClaimed != 1) {
            throw new BadRequestException(
                    "Promo code usage limit reached or promo code expired"
            );
        }

        // 2. Ensure the customer's usage document exists.
        Query usageQuery = Query.query(
                Criteria.where("promoCodeId").is(promoCode.getId())
                        .and("userId").is(user.getId())
        );

        Update initializeUsage = new Update()
                .setOnInsert("promoCodeId", promoCode.getId())
                .setOnInsert("userId", user.getId())
                .setOnInsert("usedCount", 0);

        mongoTemplate.upsert(
                usageQuery,
                initializeUsage,
                PromoCodeUserUsage.class
        );

        // 3. Atomically claim one customer redemption.
        long userClaimed =
                promoCodeUserUsageRepository.incrementUsageIfAvailable(
                        promoCode.getId(),
                        user.getId(),
                        promoCode.getMaxUsesPerUser()
                );

        if (userClaimed != 1) {
            throw new BadRequestException(
                    "You have reached your personal promo code usage limit"
            );
        }

        // 4. Save the redemption record.
        PromoCodeRedemption redemption = new PromoCodeRedemption();
        redemption.setPromoCodeId(promoCode.getId());
        redemption.setUserId(user.getId());
        redemption.setEventId(eventId);
        redemption.setOrderId(orderId);
        redemption.setDiscountAmount(discount);

        PromoCodeRedemption saved =
                promoCodeRedemptionRepository.save(redemption);

        return toRedemptionResponse(saved, promoCode.getCode());
    }

    @Override
    @Transactional
    public boolean releasePromoCodeRedemption(String orderId) {

        PromoCodeRedemption redemption =
                promoCodeRedemptionRepository.findByOrderId(orderId)
                        .orElse(null);

        // Orders without promo codes have nothing to release.
        if (redemption == null) {
            return false;
        }

        // Atomically claim ACTIVE -> RELEASED.
        // Repeated callbacks will not decrement counters again.
        long claimed = promoCodeRedemptionRepository.claimRelease(
                redemption.getId(),
                Instant.now()
        );

        if (claimed == 0) {
            return false;
        }

        long totalUpdated = promoCodeRepository
                .decrementUsageIfPositive(redemption.getPromoCodeId());

        if (totalUpdated != 1) {
            throw new IllegalStateException(
                    "Promo total usage could not be restored"
            );
        }

        long userUpdated = promoCodeUserUsageRepository
                .decrementUsageIfPositive(
                        redemption.getPromoCodeId(),
                        redemption.getUserId()
                );

        if (userUpdated != 1) {
            throw new IllegalStateException(
                    "Customer promo usage could not be restored"
            );
        }

        return true;
    }


    private PromoCodeRedemptionResponse toRedemptionResponse(
            PromoCodeRedemption redemption,
            String code
    ) {
        return new PromoCodeRedemptionResponse(
                redemption.getId(),
                redemption.getPromoCodeId(),
                redemption.getOrderId(),
                code,
                redemption.getDiscountAmount(),
                redemption.getCreatedAt()
        );
    }

    private BigDecimal calculateDiscount(
            PromoCode promoCode,
            BigDecimal orderAmount
    ) {
        BigDecimal discount;

        if (promoCode.getDiscountType() == DiscountType.PERCENTAGE) {

            discount = orderAmount
                    .multiply(promoCode.getDiscountValue())
                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);

            if (promoCode.getMaxDiscountAmount() != null) {
                discount = discount.min(
                        promoCode.getMaxDiscountAmount()
                );
            }

        } else {
            discount = promoCode.getDiscountValue();
        }

        return discount
                .min(orderAmount)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private void validatePromoRequest(PromoCodeRequest request) {

        if (request.expiresAt().isBefore(request.validFrom())
                || request.expiresAt().equals(request.validFrom())) {
            throw new BadRequestException(
                    "Expiry date must be after the start date"
            );
        }

        if (request.maxUsesPerUser() > request.maxTotalUses()) {
            throw new BadRequestException(
                    "Per-user usage limit cannot exceed total usage limit"
            );
        }

        if (request.discountType() == DiscountType.PERCENTAGE
                && request.discountValue().compareTo(
                new BigDecimal("100")) > 0) {
            throw new BadRequestException(
                    "Percentage discount cannot exceed 100"
            );
        }

        if (request.discountType() == DiscountType.FIXED
                && request.maxDiscountAmount() != null) {
            throw new BadRequestException(
                    "Maximum discount amount is only applicable to percentage discounts"
            );
        }
    }

    private PromoCodeResponse toResponse(PromoCode promoCode) {

        return new PromoCodeResponse(
                promoCode.getId(),
                promoCode.getEventId(),
                promoCode.getCode(),
                promoCode.getDiscountType(),
                promoCode.getDiscountValue(),
                promoCode.getMaxDiscountAmount(),
                promoCode.getMinimumOrderAmount(),
                promoCode.getMaxTotalUses(),
                promoCode.getMaxUsesPerUser(),
                promoCode.getUsedCount(),
                promoCode.getValidFrom(),
                promoCode.getExpiresAt(),
                promoCode.isActive(),
                promoCode.getCreatedAt()
        );
    }


}