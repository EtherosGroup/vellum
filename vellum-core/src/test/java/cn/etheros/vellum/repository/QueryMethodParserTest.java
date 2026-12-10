package cn.etheros.vellum.repository;

import cn.etheros.vellum.annotation.Entity;
import cn.etheros.vellum.annotation.Id;
import cn.etheros.vellum.exception.QueryException;
import cn.etheros.vellum.meta.EntityMeta;
import cn.etheros.vellum.meta.Metamodel;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QueryMethodParserTest {

    private final EntityMeta meta = Metamodel.of(SearchEntity.class).get(SearchEntity.class);

    @Test
    void acceptsPropertyNamesStartingWithOperatorWords() throws Exception {
        Method orderId = SearchRepository.class.getMethod("findByOrderId", String.class);
        QueryMethod parsed = QueryMethodParser.parse(orderId, meta);
        assertEquals("orderId", parsed.getPropertyName());
        assertEquals(QueryMethod.Kind.FIND_ONE, parsed.getKind());

        Method android = SearchRepository.class.getMethod("findByAndroid", String.class);
        assertEquals("android", QueryMethodParser.parse(android, meta).getPropertyName());
    }

    @Test
    void rejectsMultipleConditions() throws Exception {
        Method method = SearchRepository.class.getMethod(
                "findByOrderIdAndAndroid", String.class, String.class);
        assertThrows(QueryException.class, () -> QueryMethodParser.parse(method, meta));
    }

    interface SearchRepository extends Repository<SearchEntity, Long> {

        Optional<SearchEntity> findByOrderId(String orderId);

        Optional<SearchEntity> findByAndroid(String android);

        Optional<SearchEntity> findByOrderIdAndAndroid(String orderId, String android);
    }

    @Entity
    static class SearchEntity {

        @Id
        private Long id;

        private String orderId;

        private String android;
    }
}
