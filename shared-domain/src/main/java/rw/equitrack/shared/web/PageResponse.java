package rw.equitrack.shared.web;

import java.util.List;

public record PageResponse<T>(
		List<T> items,
		int page,
		int size,
		long totalItems,
		int totalPages) {

	public static <T> PageResponse<T> of(List<T> items, PageRequest request, long totalItems) {
		int totalPages = request.size() == 0 ? 0 : (int) Math.ceil((double) totalItems / request.size());
		return new PageResponse<>(items, request.page(), request.size(), totalItems, totalPages);
	}

	public static <T> PageResponse<T> empty(PageRequest request) {
		return new PageResponse<>(List.of(), request.page(), request.size(), 0L, 0);
	}
}
