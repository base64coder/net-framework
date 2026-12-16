package com.dtc.core.network.response;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.dtc.core.network.BusinessCode;
import com.dtc.core.network.ResponseEntity;

class ApiResponseTest {

    @Test
    void ofBusinessCode_setsMessageKey() {
        ApiResponse<String> r = ApiResponse.of(BusinessCode.NOT_FOUND);
        assertEquals(404, r.getCode());
        assertEquals(BusinessCode.NOT_FOUND.getMessageKey(), r.getMsg());
    }

    @Test
    void ofOptional_empty_notFound() {
        ApiResponse<String> r = ApiResponse.of(Optional.empty());
        assertEquals(404, r.getCode());
    }

    @Test
    void partialSuccess_uses505() {
        ApiResponse<String> r = ApiResponse.partialSuccess("partial");
        assertEquals(505, r.getCode());
        assertEquals("partial", r.getData());
        assertTrue(r.isPartialSuccess());
    }

    @Test
    void fromResponseEntity_roundTrip() {
        ResponseEntity<String> entity = ResponseEntity.of(BusinessCode.SUCCESS, "payload");
        ApiResponse<String> api = ApiResponse.fromResponseEntity(entity);
        assertEquals(200, api.getCode());
        assertEquals(BusinessCode.SUCCESS.getMessageKey(), api.getMsg());
        assertEquals("payload", api.getData());
    }

    @Test
    void isError_excludesPartialSuccess() {
        assertFalse(ApiResponse.partialSuccess("x").isError());
        assertTrue(ApiResponse.fail().isError());
    }
}
