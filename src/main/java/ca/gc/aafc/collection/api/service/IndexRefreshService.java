package ca.gc.aafc.collection.api.service;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.gc.aafc.collection.api.dto.CollectingEventDto;
import ca.gc.aafc.collection.api.dto.MaterialSampleDto;
import ca.gc.aafc.collection.api.dto.ProjectDto;
import ca.gc.aafc.collection.api.dto.SiteDto;
import ca.gc.aafc.collection.api.dto.StorageUnitDto;
import ca.gc.aafc.collection.api.dto.TransactionDto;
import ca.gc.aafc.dina.jpa.BaseDAO;
import ca.gc.aafc.dina.messaging.message.DocumentOperationNotification;
import ca.gc.aafc.dina.messaging.message.DocumentOperationType;
import ca.gc.aafc.dina.messaging.producer.DocumentOperationNotificationMessageProducer;

/**
 * Service used to send a notification to refresh a document in the search index.
 */
@Service
@ConditionalOnProperty(prefix = "dina.messaging", name = "isProducer", havingValue = "true")
public class IndexRefreshService {

  private static final String MAT_SAMPLE_SQL = "SELECT uuid FROM MaterialSample t ORDER BY id";
  private static final String STORAGE_SQL = "SELECT uuid FROM StorageUnit t ORDER BY id";
  private static final String COLLECTING_EVENT_HQL = "SELECT uuid FROM CollectingEvent t ORDER BY id";
  private static final String PROJECT_HQL = "SELECT uuid FROM Project t ORDER BY id";
  private static final String TRANSACTION_HQL = "SELECT uuid FROM Transaction ORDER BY id";
  private static final String SITE_HQL = "SELECT uuid FROM Site t ORDER BY id";

  private final DocumentOperationNotificationMessageProducer searchRabbitMQMessageProducer;
  private final Map<String, String> supportedDocumentTypes;
  private final BaseDAO baseDAO;

  public IndexRefreshService(DocumentOperationNotificationMessageProducer searchRabbitMQMessageProducer,
                             BaseDAO baseDAO) {
    this.searchRabbitMQMessageProducer = searchRabbitMQMessageProducer;
    this.baseDAO = baseDAO;

    // supported document types
    supportedDocumentTypes = Map.of(
      MaterialSampleDto.TYPENAME, MAT_SAMPLE_SQL,
      StorageUnitDto.TYPENAME, STORAGE_SQL,
      CollectingEventDto.TYPENAME, COLLECTING_EVENT_HQL,
      ProjectDto.TYPENAME, PROJECT_HQL,
      TransactionDto.TYPENAME, TRANSACTION_HQL,
      SiteDto.TYPENAME, SITE_HQL
    );
  }

  public void reindexDocument(String docId, String type) {
    if (!supportedDocumentTypes.containsKey(type)) {
      throw new IllegalStateException("Unsupported document type");
    }

    DocumentOperationNotification don = DocumentOperationNotification.builder()
      .documentId(docId)
      .documentType(type)
      .operationType(DocumentOperationType.UPDATE).build();
    searchRabbitMQMessageProducer.send(don);
  }

  /**
   * Usually the transaction boundaries are at the repository level but here we only need one for
   * reindexAll
   * @param type
   */
  @Transactional(readOnly = true)
  public void reindexAll(String type) {

    if (!supportedDocumentTypes.containsKey(type)) {
      throw new IllegalStateException("Unsupported document type");
    }

    Stream<UUID> objStream =
      baseDAO.streamAllByQuery(UUID.class, supportedDocumentTypes.get(type), null);

    objStream.forEach(uuid -> {
      DocumentOperationNotification don = DocumentOperationNotification.builder()
        .documentId(uuid.toString())
        .documentType(type)
        .operationType(DocumentOperationType.UPDATE).build();
      searchRabbitMQMessageProducer.send(don);
    });
  }
}
