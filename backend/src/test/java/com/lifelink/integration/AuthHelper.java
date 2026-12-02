package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.test.web.servlet.MockMvc;
import java.util.Map;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

@RequiredArgsConstructor
public class AuthHelper {
    private final MockMvc mvc;
    private final ObjectMapper json;

    public String login(String email, String password) throws Exception {
        String result = mvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", email, "password", password))))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        Map<String, String> resp = json.readValue(result, Map.class);
        return resp.get("accessToken");
    }

    public void updateLocation(String token, double latitude, double longitude) throws Exception {
        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("latitude", latitude, "longitude", longitude))))
            .andExpect(status().isOk());
    }

    public String registerAndLoginDonor(Map<String, Object> data) throws Exception {
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json")
                .content(json.writeValueAsString(data)))
            .andDo(print())
            .andExpect(status().isCreated());
        return login((String) data.get("email"), (String) data.get("password"));
    }

    public String registerAndLoginHospital(Map<String, Object> data) throws Exception {
        mvc.perform(post("/api/v1/auth/register/hospital")
                .contentType("application/json")
                .content(json.writeValueAsString(data)))
            .andDo(print())
            .andExpect(status().isCreated());
        return login((String) data.get("email"), (String) data.get("password"));
    }
}