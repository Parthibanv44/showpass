package com.showpass.repository;

import com.showpass.model.PromoCodeUserUsage;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;

import java.util.Optional;

public interface PromoCodeUserUsageRepository
        extends MongoRepository<PromoCodeUserUsage, String> {

    Optional<PromoCodeUserUsage> findByPromoCodeIdAndUserId(
            String promoCodeId,
            String userId
    );

    @Query("""
    {
      'promoCodeId': ?0,
      'userId': ?1,
      'usedCount': { '$lt': ?2 }
    }
    """)
    @Update("{ '$inc': { 'usedCount': 1 } }")
    long incrementUsageIfAvailable(
            String promoCodeId,
            String userId,
            int maxUsesPerUser
    );

    @Query("""
{
  'promoCodeId': ?0,
  'userId': ?1,
  'usedCount': { '$gt': 0 }
}
""")
    @Update("{ '$inc': { 'usedCount': -1 } }")
    long decrementUsageIfPositive(
            String promoCodeId,
            String userId
    );


}