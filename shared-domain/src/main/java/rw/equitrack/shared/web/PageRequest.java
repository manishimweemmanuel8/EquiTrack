package rw.equitrack.shared.web;

public record PageRequest(int page, int size, String sort, Direction direction) {

	public static final int DEFAULT_SIZE = 25;
	public static final int MAX_SIZE = 200;

	public PageRequest {
		if (page < 0) {
			page = 0;
		}
		if (size <= 0) {
			size = DEFAULT_SIZE;
		}
		if (size > MAX_SIZE) {
			size = MAX_SIZE;
		}
		if (direction == null) {
			direction = Direction.ASC;
		}
	}

	public static PageRequest of(Integer page, Integer size, String sort, String direction) {
		return new PageRequest(
				page == null ? 0 : page,
				size == null ? DEFAULT_SIZE : size,
				sort,
				Direction.from(direction));
	}

	public int offset() {
		return page * size;
	}

	public enum Direction {
		ASC, DESC;

		public static Direction from(String value) {
			if (value == null) {
				return ASC;
			}
			return "desc".equalsIgnoreCase(value) ? DESC : ASC;
		}
	}
}
