package com.dryfood.service;

import com.dryfood.model.Order.Status;

/**
 * So luong don hang theo tung trang thai.
 */
public record StatusCount(Status status, long count) {
}
