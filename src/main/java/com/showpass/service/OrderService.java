
package com.showpass.service;

import com.showpass.dto.request.OrderRequest;
import com.showpass.dto.response.OrderResponse;

import java.util.List;

public interface OrderService {

    OrderResponse createOrder(
            OrderRequest request,
            String userEmail
    );

    List<OrderResponse> getMyOrders(String userEmail);

    OrderResponse getOrderById(
            String orderId,
            String userEmail
    );
}
