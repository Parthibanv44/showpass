package com.showpass.repository;

import com.showpass.model.PromoCodeRedemption;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PromoCodeRedemptionRepository
        extends MongoRepository<PromoCodeRedemption, String> {

    List<PromoCodeRedemption> findByPromoCodeIdAndUserId(
            String promoCodeId,
            String userId
    );

    long countByPromoCodeIdAndUserId(
            String promoCodeId,
            String userId
    );

    long countByPromoCodeId(String promoCodeId);

    boolean existsByOrderId(String orderId);

    @Query("{ '_id': ?0, 'active': true, 'usedCount': { '$lt': ?1 } }")
    @Update("{ '$inc': { 'usedCount': 1 } }")
    long incrementUsageIfAvailable(String promoCodeId, int maxTotalUses);

    Optional<PromoCodeRedemption> findByOrderId(String orderId);

    @Query("""
{
  '_id': ?0,
  '$or': [
    { 'status': 'ACTIVE' },
    { 'status': { '$exists': false } }
  ]
}
""")
    @Update("""
{
  '$set': {
    'status': 'RELEASED',
    'releasedAt': ?1
  }
}
""")
    long claimRelease(String redemptionId, Instant releasedAt);
}