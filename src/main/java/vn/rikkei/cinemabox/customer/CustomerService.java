package vn.rikkei.cinemabox.customer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.BadRequestException;
import vn.rikkei.cinemabox.common.ConflictException;
import vn.rikkei.cinemabox.common.PageResponse;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;

import java.time.LocalDateTime;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional
    public CustomerResponse create(CreateCustomerRequest req) {
        if (customerRepository.existsByEmail(req.email())) {
            throw new ConflictException("Email đã tồn tại: " + req.email());
        }

        Customer customer = new Customer();
        customer.setFullName(req.fullName().trim());
        customer.setEmail(req.email().trim());
        customer.setPhone(req.phone());
        customer.setMemberLevel(req.memberLevel() != null ? req.memberLevel() : "STANDARD");
        if (customer.getCreatedAt() == null) {
            customer.setCreatedAt(LocalDateTime.now());
        }

        return CustomerResponse.from(customerRepository.save(customer));
    }

    @Transactional(readOnly = true)
    public CustomerResponse getById(Long id) {
        Customer customer = customerRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + id));
        return CustomerResponse.from(customer);
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> list(int page, int size, String memberLevel) {
        if (page < 0) {
            throw new BadRequestException("Tham số page phải >= 0");
        }
        if (size < 1 || size > 25) {
            throw new BadRequestException("Tham số size phải từ 1 đến 25");
        }
        if (memberLevel != null && !memberLevel.equals("STANDARD") && !memberLevel.equals("GOLD")) {
            throw new BadRequestException("memberLevel chỉ nhận STANDARD hoặc GOLD");
        }

        PageRequest pageable = PageRequest.of(page, size, Sort.by("id").ascending());
        Page<Customer> result = (memberLevel != null)
            ? customerRepository.findByMemberLevel(memberLevel, pageable)
            : customerRepository.findAll(pageable);

        return PageResponse.from(result.map(CustomerResponse::from));
    }
}
