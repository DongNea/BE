package org.example.dongnea.domain.item.custom;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiClientTest {
    @Test
    void requestAndPng() throws Exception {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        var client = new CustomImageClient(builder, "fake-key");
        var order = new ObjectMapper().readValue(CustomItemApiTest.BODY, CustomDtos.Order.class);
        String png = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8DwHwAFgAI/ScLttAAAAABJRU5ErkJggg==";
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/interactions"))
                .andExpect(header("x-goog-api-key", "fake-key"))
                .andExpect(header("Api-Revision", "2026-05-20"))
                .andExpect(jsonPath("$.model").value("gemini-nano-banana-3"))
                .andExpect(jsonPath("$.response_format.background").value("transparent"))
                .andExpect(jsonPath("$.input[0].text").value(client.prompt(order)))
                .andRespond(withSuccess("""
                        {"steps":[{"type":"model_output","content":[{"type":"text","text":"ok"},
                        {"type":"image","data":"%s"}]}]}
                        """.formatted(png), MediaType.APPLICATION_JSON));
        assertTrue(client.prompt(order).contains("책상"));
        assertTrue(client.prompt(order).contains("Strict Isometric Perspective"));
        assertArrayEquals(Base64.getDecoder().decode(png), client.generate(order));
        server.verify();
    }

    @Test
    void missingKeyDisablesGeneration() throws Exception {
        assertFalse(new CustomImageClient("").configured());
    }
}
