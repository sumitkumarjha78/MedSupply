package com.medsupply.inventory_service.client;

import com.medsupply.inventory_service.dto.response.SupplierVerificationResponse;
import com.medsupply.inventory_service.exception.ExternalServiceException;
import com.medsupply.inventory_service.exception.SupplierNotVerifiedException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

@Component
public class SupplierVerificationClient {

    private final RestClient supplierRestClient;

    public SupplierVerificationClient(
            @Qualifier("supplierRestClient") RestClient supplierRestClient) {
        this.supplierRestClient = supplierRestClient;
    }

    public SupplierVerificationResponse verify(UUID supplierUserId) {
        try {
            SupplierVerificationResponse response = supplierRestClient.get()
                    .uri("/api/internal/suppliers/by-user/{userId}/verification", supplierUserId)
                    .retrieve()
                    .body(SupplierVerificationResponse.class);

            if (response == null) {
                throw new ExternalServiceException(
                        "Supplier Service returned an empty verification response");
            }
            return response;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                throw new SupplierNotVerifiedException(
                        "No supplier profile found for supplier user: " + supplierUserId);
            }
            throw new ExternalServiceException(
                    "Supplier Service returned HTTP " + ex.getStatusCode().value(), ex);
        } catch (RestClientException ex) {
            throw new ExternalServiceException("Supplier Service is unavailable", ex);
        }
    }
}
