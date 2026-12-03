package ca.yorku.group12.eecs4413.payment.mapper;

import org.mapstruct.Mapper;
import ca.yorku.group12.eecs4413.payment.dto.PaymentResponse;
import ca.yorku.group12.eecs4413.payment.entity.Payment;

@Mapper(componentModel = "spring")
public interface PaymentMapper {
    PaymentResponse toResponse(Payment payment);
}
