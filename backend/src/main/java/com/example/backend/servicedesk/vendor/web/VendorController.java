package com.example.backend.servicedesk.vendor.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.vendor.application.RequestVendors;
import com.example.backend.servicedesk.vendor.application.VendorBook;
import com.example.backend.servicedesk.vendor.domain.Vendor;
import com.example.backend.servicedesk.vendor.domain.VendorId;
import com.example.backend.servicedesk.vendor.domain.VendorTicket;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class VendorController {

    record VendorResponse(UUID id, String name, String contact) {

        static VendorResponse of(Vendor vendor) {
            return new VendorResponse(vendor.id().value(), vendor.name(), vendor.contact());
        }
    }

    record VendorBody(@NotNull String name, @NotNull String contact) {}

    record TicketResponse(@Nullable VendorResponse vendor, String reference) {

        static TicketResponse of(@Nullable VendorTicket ticket) {
            return ticket == null
                    ? new TicketResponse(null, "")
                    : new TicketResponse(VendorResponse.of(ticket.vendor()), ticket.reference());
        }
    }

    record TicketBody(@NotNull UUID vendorId, @NotNull String reference) {}

    private final VendorBook book;
    private final RequestVendors requests;

    VendorController(VendorBook book, RequestVendors requests) {
        this.book = book;
        this.requests = requests;
    }

    @GetMapping("/api/vendors")
    List<VendorResponse> list() {
        return book.list().stream().map(VendorResponse::of).toList();
    }

    @PostMapping("/api/vendors")
    @ResponseStatus(HttpStatus.CREATED)
    VendorResponse add(@Valid @RequestBody VendorBody body, @AuthenticationPrincipal SignedInUser signedIn) {
        return VendorResponse.of(book.add(body.name(), body.contact(), signedIn.user()));
    }

    @PutMapping("/api/vendors/{id}")
    VendorResponse change(
            @PathVariable UUID id,
            @Valid @RequestBody VendorBody body,
            @AuthenticationPrincipal SignedInUser signedIn) {
        return VendorResponse.of(book.change(new VendorId(id), body.name(), body.contact(), signedIn.user()));
    }

    @DeleteMapping("/api/vendors/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable UUID id, @AuthenticationPrincipal SignedInUser signedIn) {
        book.remove(new VendorId(id), signedIn.user());
    }

    @GetMapping("/api/requests/{key}/vendor")
    TicketResponse ticket(@PathVariable String key) {
        return TicketResponse.of(requests.ticketOf(RequestKey.parse(key)).orElse(null));
    }

    @PutMapping("/api/requests/{key}/vendor")
    TicketResponse record(@PathVariable String key, @Valid @RequestBody TicketBody body) {
        return TicketResponse.of(
                requests.record(RequestKey.parse(key), new VendorId(body.vendorId()), body.reference()));
    }

    @DeleteMapping("/api/requests/{key}/vendor")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clear(@PathVariable String key) {
        requests.clear(RequestKey.parse(key));
    }
}
