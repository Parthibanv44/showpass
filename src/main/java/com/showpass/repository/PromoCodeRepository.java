package com.showpass.repository;

import com.showpass.model.PromoCode;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PromoCodeRepository
        extends MongoRepository<PromoCode, String> {

    Optional<PromoCode> findByEventIdAndCode(
            String eventId,
            String code
    );

    List<PromoCode> findByEventId(String eventId);

    List<PromoCode> findByEventIdAndActiveTrue(String eventId);

    boolean existsByEventIdAndCode(
            String eventId,
            String code
    );

    @Query("""
    {
      '_id': ?0,
      'active': true,
      'usedCount': { '$lt': ?1 },
      'validFrom': { '$lte': ?2 },
      'expiresAt': { '$gt': ?2 }
    }
    """)
    @Update("{ '$inc': { 'usedCount': 1 } }")
    long incrementUsageIfAvailable(
            String promoCodeId,
            int maxTotalUses,
            Instant now
    );

    @Query("""
{
  '_id': ?0,
  'usedCount': { '$gt': 0 }
}
""")
    @Update("{ '$inc': { 'usedCount': -1 } }")
    long decrementUsageIfPositive(String promoCodeId);
}