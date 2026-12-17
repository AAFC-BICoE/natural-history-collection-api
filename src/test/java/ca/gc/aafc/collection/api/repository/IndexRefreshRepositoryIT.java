package ca.gc.aafc.collection.api.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.springframework.hateoas.EntityModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import ca.gc.aafc.collection.api.CollectionModuleBaseIT;
import ca.gc.aafc.collection.api.dto.CollectingEventDto;
import ca.gc.aafc.collection.api.dto.IndexRefreshDto;
import ca.gc.aafc.collection.api.dto.MaterialSampleDto;
import ca.gc.aafc.collection.api.dto.SiteDto;
import ca.gc.aafc.collection.api.entities.CollectingEvent;
import ca.gc.aafc.collection.api.entities.MaterialSample;
import ca.gc.aafc.collection.api.entities.Site;
import ca.gc.aafc.collection.api.service.IndexRefreshService;
import ca.gc.aafc.collection.api.testsupport.factories.CollectingEventFactory;
import ca.gc.aafc.collection.api.testsupport.factories.MaterialSampleFactory;
import ca.gc.aafc.collection.api.testsupport.factories.SiteFactory;
import ca.gc.aafc.dina.jpa.BaseDAO;
import ca.gc.aafc.dina.messaging.message.DocumentOperationNotification;
import ca.gc.aafc.dina.messaging.producer.DocumentOperationNotificationMessageProducer;
import ca.gc.aafc.dina.security.auth.DinaAdminCUDAuthorizationService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class IndexRefreshRepositoryIT extends CollectionModuleBaseIT {

  @Inject
  private BaseDAO baseDAO;

  @Inject
  private DinaAdminCUDAuthorizationService dinaAdminCUDAuthorizationService;

  @Test
  public void indexRefreshRepository_onRefreshAll_messageSent() {
    // we are not using beans to avoid the RabbitMQ part
    List<DocumentOperationNotification> messages = new ArrayList<>();
    DocumentOperationNotificationMessageProducer messageProducer = messages::add;

    IndexRefreshService service = new IndexRefreshService(messageProducer, baseDAO);
    IndexRefreshRepository repo = new IndexRefreshRepository(dinaAdminCUDAuthorizationService, service);

    // --- Test material-sample ---
    MaterialSample
      ms = materialSampleService.create(MaterialSampleFactory.newMaterialSampleNoRelationships().build());

    IndexRefreshDto dto = new IndexRefreshDto();
    dto.setDocType(MaterialSampleDto.TYPENAME);
    repo.handlePost(EntityModel.of(dto));

    assertFalse(messages.isEmpty());
    // the database could have more records from other tests
    assertTrue(messages.stream().anyMatch(doc -> Objects.equals(doc.getDocumentId(), ms.getUuid().toString())));
    messages.clear();

    // --- Test collecting-event ---
    CollectingEvent ce = collectingEventService.create(CollectingEventFactory.newCollectingEvent().build());
    dto = new IndexRefreshDto();
    dto.setDocType(CollectingEventDto.TYPENAME);
    repo.handlePost(EntityModel.of(dto));

    assertFalse(messages.isEmpty());
    // the database could have more records from other tests
    assertTrue(messages.stream().anyMatch(doc -> Objects.equals(doc.getDocumentId(), ce.getUuid().toString())));
    messages.clear();

    // --- Test site ---
    Site site = siteService.create(SiteFactory.newSite().build());
    dto = new IndexRefreshDto();
    dto.setDocType(SiteDto.TYPENAME);
    ResponseEntity<?> response = repo.handlePost(EntityModel.of(dto));

    assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
    assertFalse(messages.isEmpty());
    assertTrue(messages.stream().allMatch(doc -> SiteDto.TYPENAME.equals(doc.getDocumentType())));
    // the database could have more records from other tests
    assertTrue(messages.stream().anyMatch(doc -> Objects.equals(doc.getDocumentId(), site.getUuid().toString())));
  }

  @Test
  public void indexRefreshRepository_onRefreshSingleSite_messageSent() {
    List<DocumentOperationNotification> messages = new ArrayList<>();
    DocumentOperationNotificationMessageProducer messageProducer = messages::add;

    IndexRefreshService service = new IndexRefreshService(messageProducer, baseDAO);
    IndexRefreshRepository repo = new IndexRefreshRepository(dinaAdminCUDAuthorizationService, service);

    Site site = siteService.create(SiteFactory.newSite().build());

    IndexRefreshDto dto = new IndexRefreshDto(site.getUuid(), SiteDto.TYPENAME);
    ResponseEntity<?> response = repo.handlePost(EntityModel.of(dto));

    assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
    assertEquals(1, messages.size());
    assertEquals(site.getUuid().toString(), messages.getFirst().getDocumentId());
    assertEquals(SiteDto.TYPENAME, messages.getFirst().getDocumentType());
  }

}
