package ca.yorku.group12.eecs4413.reservation.entity;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum MachineType {
	WASHER("W"),
	DRYER("D");

	private final String code;

	MachineType(String code) {
		this.code = code;
	}

	public String getCode() {
		return code;
	}
	
	@JsonCreator
	public static MachineType fromCode(String code) {
		if (code == null) {
			throw new IllegalArgumentException("Unknown machine type code: null");
		}
		for (MachineType type : values()) {
			if (type.code.equals(code) || type.name().equals(code)) {
				return type;
			}
		}

		throw new IllegalArgumentException("Unknown machine type code: " + code);
	}
}
