package edu.course.demo.venue;

import java.util.LinkedHashMap;
import java.util.Map;

/** 内存保存场地登记记录，键为 "activityId:room"。 */
public class VenueStore {

    private final Map<String, String> records = new LinkedHashMap<>();

    public void reserve(String activityId, String room) {
        String key = activityId + ":" + room;
        records.put(key, room);
    }

    public int getRegisteredCount() {
        return records.size();
    }

    public boolean contains(String activityId, String room) {
        return records.containsKey(activityId + ":" + room);
    }
}
