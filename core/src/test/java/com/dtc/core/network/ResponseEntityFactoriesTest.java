package com.dtc.core.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dtc.core.network.BusinessCode;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * {@link ResponseEntity} 工厂：{@code of(BusinessCode)}、{@code of(Optional)}、{@code partialSuccess}。
 */
class ResponseEntityFactoriesTest {

    @Test
    void ofBusinessCode_notFound_setsHttp404AndMessageKey() {
        ResponseEntity<String> r = ResponseEntity.of(BusinessCode.NOT_FOUND);
        assertEquals(404, r.getStatusCode());
        assertEquals(404, r.getBusinessCode());
        assertEquals(BusinessCode.NOT_FOUND.getMessageKey(), r.getMessage());
        assertNull(r.getBody());
    }

    @Test
    void ofBusinessCode_success_withBody() {
        ResponseEntity<String> r = ResponseEntity.of(BusinessCode.SUCCESS, "x");
        assertEquals(200, r.getStatusCode());
        assertEquals(200, r.getBusinessCode());
        assertEquals(BusinessCode.SUCCESS.getMessageKey(), r.getMessage());
        assertEquals("x", r.getBody());
    }

    @Test
    void ofBusinessCode_partialSuccess_usesHttp200() {
        ResponseEntity<String> r = ResponseEntity.of(BusinessCode.PARTIAL_SUCCESS, "{}");
        assertEquals(200, r.getStatusCode());
        assertEquals(505, r.getBusinessCode());
        assertEquals(BusinessCode.PARTIAL_SUCCESS.getMessageKey(), r.getMessage());
        assertEquals("{}", r.getBody());
    }

    @Test
    void partialSuccess_delegatesToPartialBusinessCode() {
        ResponseEntity<Integer> r = ResponseEntity.partialSuccess(1);
        assertTrue(r.isPartialSuccess());
        assertEquals(200, r.getStatusCode());
        assertEquals(505, r.getBusinessCode());
        assertEquals(1, r.getBody());
    }

    @Test
    void partialSuccess_customMessageKey() {
        ResponseEntity<String> r = ResponseEntity.partialSuccess("CUSTOM_PARTIAL_KEY", "b");
        assertEquals(200, r.getStatusCode());
        assertEquals(505, r.getBusinessCode());
        assertEquals("CUSTOM_PARTIAL_KEY", r.getMessage());
        assertEquals("b", r.getBody());
    }

    @Test
    void ofOptional_present_ok() {
        ResponseEntity<String> r = ResponseEntity.of(Optional.of("data"));
        assertEquals(200, r.getStatusCode());
        assertEquals("data", r.getBody());
        assertTrue(r.isBusinessSuccess());
    }

    @Test
    void ofOptional_empty_notFound() {
        ResponseEntity<String> r = ResponseEntity.of(Optional.empty());
        assertEquals(404, r.getStatusCode());
        assertEquals(BusinessCode.NOT_FOUND.getMessageKey(), r.getMessage());
        assertNull(r.getBody());
    }

    @Test
    void ofOptional_empty_customIfEmpty() {
        ResponseEntity<String> r = ResponseEntity.of(Optional.empty(), BusinessCode.CONFLICT);
        assertEquals(409, r.getStatusCode());
        assertEquals(BusinessCode.CONFLICT.getMessageKey(), r.getMessage());
    }
}
