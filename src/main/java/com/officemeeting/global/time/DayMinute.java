package com.officemeeting.global.time;

/** 하루 안의 시각을 자정부터 지난 분으로 다룬다. LocalTime은 24:00을 표현하지 못한다. */
public final class DayMinute {

	private DayMinute() {
	}

	/** "HH:mm" 형식. 24:00은 1440이다. */
	public static int parse(String time) {
		return Integer.parseInt(time.substring(0, 2)) * 60 + Integer.parseInt(time.substring(3));
	}

	public static String format(int minute) {
		return "%02d:%02d".formatted(minute / 60, minute % 60);
	}

}
