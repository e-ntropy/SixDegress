package com.sixdegrees.starter.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sixdegrees.sdk.request.FileDeleteRequest;
import com.sixdegrees.sdk.request.FileEditRequest;
import com.sixdegrees.sdk.request.FileTicketRequest;
import com.sixdegrees.sdk.request.FileSearchRequest;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
public class FileJsonConfig implements WebMvcConfigurer {
    @Override
    public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        // Reject fractional IDs instead of truncating them to another file's ID.
        for (HttpMessageConverter<?> converter : converters) {
            if (!(converter instanceof MappingJackson2HttpMessageConverter)) continue;
            MappingJackson2HttpMessageConverter json = (MappingJackson2HttpMessageConverter) converter;
            ObjectMapper strict = json.getObjectMapper().copy()
                    .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                    .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
            ObjectMapper tickets = strict.copy().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
            json.registerObjectMappersForType(FileTicketRequest.class, map -> map.put(MediaType.APPLICATION_JSON, tickets));
            for (Class<?> type : new Class<?>[]{FileDeleteRequest.class, FileEditRequest.class, FileSearchRequest.class}) {
                json.registerObjectMappersForType(type, map -> map.put(MediaType.APPLICATION_JSON, strict));
            }
        }
    }
}
