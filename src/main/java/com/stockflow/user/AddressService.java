package com.stockflow.user;

import com.stockflow.security.AuthenticatedUser;
import com.stockflow.user.dto.AddressRequest;
import com.stockflow.user.dto.AddressResponse;
import com.stockflow.user.entity.Address;
import com.stockflow.user.repository.AddressRepository;
import com.stockflow.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class AddressService {
    private final AddressRepository addressRepository;
    private final UserRepository userRepository;

    public AddressService(AddressRepository addressRepository, UserRepository userRepository) {
        this.addressRepository = addressRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> list(AuthenticatedUser principal) {
        return addressRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(principal.id())
                .stream().map(this::toResponse).toList();
    }

    @Transactional
    public AddressResponse create(AuthenticatedUser principal, AddressRequest request) {
        Address address = new Address();
        address.setUser(userRepository.findById(principal.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found.")));
        apply(address, request);
        boolean firstAddress = addressRepository.findByUserId(principal.id()).isEmpty();
        if (request.defaultAddress() || firstAddress) {
            clearDefault(principal.id());
            address.setDefault(true);
        }
        return toResponse(addressRepository.save(address));
    }

    @Transactional
    public AddressResponse update(AuthenticatedUser principal, Long addressId, AddressRequest request) {
        Address address = findOwned(principal.id(), addressId);
        apply(address, request);
        if (request.defaultAddress()) {
            clearDefault(principal.id());
            address.setDefault(true);
        }
        return toResponse(addressRepository.save(address));
    }

    @Transactional
    public void delete(AuthenticatedUser principal, Long addressId) {
        Address address = findOwned(principal.id(), addressId);
        boolean wasDefault = address.isDefault();
        addressRepository.delete(address);
        if (wasDefault) {
            addressRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(principal.id()).stream()
                    .findFirst().ifPresent(next -> {
                        next.setDefault(true);
                        addressRepository.save(next);
                    });
        }
    }

    private Address findOwned(Long userId, Long addressId) {
        return addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Address not found."));
    }

    private void clearDefault(Long userId) {
        addressRepository.findByUserId(userId).stream()
                .filter(Address::isDefault)
                .forEach(address -> address.setDefault(false));
    }

    private void apply(Address address, AddressRequest request) {
        address.setFullName(request.fullName().trim());
        address.setPhone(request.phone().trim());
        address.setLine1(request.line1().trim());
        address.setLine2(request.line2() == null || request.line2().isBlank() ? null : request.line2().trim());
        address.setCity(request.city().trim());
        address.setState(request.state().trim());
        address.setPostalCode(request.postalCode().trim());
        address.setCountry(request.country() == null || request.country().isBlank() ? "India" : request.country().trim());
        address.setDefault(request.defaultAddress());
    }

    private AddressResponse toResponse(Address address) {
        return new AddressResponse(address.getId(), address.getFullName(), address.getPhone(), address.getLine1(),
                address.getLine2(), address.getCity(), address.getState(), address.getPostalCode(), address.getCountry(),
                address.isDefault());
    }
}
