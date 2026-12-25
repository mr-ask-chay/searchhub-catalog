package com.codewalnut.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.HashSet;
import java.util.Set;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ProductSearchIntegrationTest {

    private static final Set<String> EXPECTED_PUBLIC_KEYS = Set.of("id", "name", "category", "priceCents");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    // A3: q=" ALPHA ", category TOOLS returns FIX-001, FIX-002, FIX-003 in order; never FIX-004
    @Test
    void a3_trimmedCaseInsensitivePrefixExcludesInactive() throws Exception {
        mockMvc.perform(get("/api/products/search")
                        .param("q", " ALPHA ")
                        .param("category", "TOOLS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(3)))
                .andExpect(jsonPath("$.items[0].id").value("FIX-001"))
                .andExpect(jsonPath("$.items[1].id").value("FIX-002"))
                .andExpect(jsonPath("$.items[2].id").value("FIX-003"))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    // A4: q="A+B" returns only FIX-005; q=".*" returns zero
    @Test
    void a4_regexCharactersAreTreatedLiterally() throws Exception {
        mockMvc.perform(get("/api/products/search").param("q", "A+B"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value("FIX-005"));

        mockMvc.perform(get("/api/products/search").param("q", ".*"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    // A5: category OFFICE with q=alpha returns FIX-007; invalid category TO -> 400
    @Test
    void a5_categoryFilteringAndValidation() throws Exception {
        mockMvc.perform(get("/api/products/search")
                        .param("q", "alpha")
                        .param("category", "OFFICE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value("FIX-007"));

        mockMvc.perform(get("/api/products/search").param("category", "TO"))
                .andExpect(status().isBadRequest());
    }

    // A6: pagination across page 0, 1, and out-of-range valid page 2
    @Test
    void a6_paginationBoundaries() throws Exception {
        mockMvc.perform(get("/api/products/search")
                        .param("q", "alpha")
                        .param("category", "TOOLS")
                        .param("size", "2")
                        .param("page", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].id").value("FIX-001"))
                .andExpect(jsonPath("$.items[1].id").value("FIX-002"))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/products/search")
                        .param("q", "alpha")
                        .param("category", "TOOLS")
                        .param("size", "2")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value("FIX-003"))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/products/search")
                        .param("q", "alpha")
                        .param("category", "TOOLS")
                        .param("size", "2")
                        .param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    // A7 + F1: invalid pagination, explicit blanks, overflow, q length > 80 -> 400
    @Test
    void a7_invalidParametersReturn400() throws Exception {
        mockMvc.perform(get("/api/products/search").param("page", "")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("size", "")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("page", "-1")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("page", "1001")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("page", "999999999999")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("size", "0")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("size", "101")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("size", "abc")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("size", "999999999999")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("q", "a".repeat(81))).andExpect(status().isBadRequest());
    }

    // F1: omitted page/size use defaults (0, 20); valid upper limits (1000, 100) succeed
    @Test
    void f1_defaultsAndUpperLimits() throws Exception {
        mockMvc.perform(get("/api/products/search"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.items", hasSize(20)));

        mockMvc.perform(get("/api/products/search")
                        .param("page", "1000")
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1000))
                .andExpect(jsonPath("$.size").value(100));
    }

    // F2: response items expose strictly the 4 public fields (no active or nameKey)
    @Test
    void f2_publicResponseFieldsOnly() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/products/search")
                        .param("q", "alpha")
                        .param("category", "TOOLS"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        JsonNode items = root.get("items");

        for (JsonNode item : items) {
            Set<String> actualKeys = new HashSet<>();
            item.fieldNames().forEachRemaining(actualKeys::add);
            assertEquals(EXPECTED_PUBLIC_KEYS, actualKeys);
        }
    }
}