package com.fixgo.model.dto;

// Sau khi chấm điểm, hàng đợi chỉ cần biết mời ai và thứ tự ưu tiên.
public record CandidateDTO(Long technicianId, double score) {
}
