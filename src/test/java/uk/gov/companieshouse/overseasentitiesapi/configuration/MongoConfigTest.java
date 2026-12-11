package uk.gov.companieshouse.overseasentitiesapi.configuration;

import com.mongodb.client.MongoClient;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import uk.gov.companieshouse.overseasentitiesapi.converter.DocumentTransformerFactory;
import uk.gov.companieshouse.overseasentitiesapi.model.dao.OverseasEntitySubmissionDao;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MongoConfigTest {

    @Mock
    private Environment environment;

    @Mock
    private DocumentTransformerFactory documentTransformerFactory;

    @Mock
    private MongoClient mongoClient;

    @Test
    void createsMongoTemplateUsingInjectedClientAndCustomConverter() {
        when(environment.getProperty("overseas.entities.mongodb.dbname")).thenReturn("db-name");

        MongoTemplate mongoTemplate = new MongoConfig().mongoTemplate(
                mongoClient, environment, documentTransformerFactory);

        mongoTemplate.getDb();
        verify(mongoClient).getDatabase("db-name");
        MappingMongoConverter converter = (MappingMongoConverter) mongoTemplate.getConverter();
        assertTrue(converter.getCustomConversions().hasCustomReadTarget(Document.class, OverseasEntitySubmissionDao.class));
    }
}
