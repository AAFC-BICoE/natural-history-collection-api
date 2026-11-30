package ca.gc.aafc.collection.api.service;

import org.apache.commons.lang3.tuple.Pair;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import ca.gc.aafc.collection.api.entities.CollectionControlledVocabularyItem;
import ca.gc.aafc.dina.jpa.BaseDAO;

import static ca.gc.aafc.collection.api.config.CollectionVocabularyConfiguration.TAXONOMIC_RANK_VOCAB_UUID;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.NonNull;

/**
 * Provides the keys of the taxonomic ranks defined in the taxonomic_rank controlled vocabulary.
 * The cache is evicted by {@link CollectionControlledVocabularyItemService}.
 */
@Component
public class TaxonomicRankProvider {

  public static final String CACHE_NAME = "taxonomic_rank_cache";

  private static final String RANK_KEYS_QUERY = "select i.key from "
    + CollectionControlledVocabularyItem.class.getName()
    + " i where i.controlledVocabulary.uuid = :vocabUuid";

  private final BaseDAO baseDAO;

  public TaxonomicRankProvider(@NonNull BaseDAO baseDAO) {
    this.baseDAO = baseDAO;
  }

  @Cacheable(CACHE_NAME)
  public Set<String> getKnownTaxonomicRanks() {
    return new HashSet<>(baseDAO.findAllByQuery(String.class, RANK_KEYS_QUERY,
      List.of(Pair.of("vocabUuid", TAXONOMIC_RANK_VOCAB_UUID))));
  }
}
