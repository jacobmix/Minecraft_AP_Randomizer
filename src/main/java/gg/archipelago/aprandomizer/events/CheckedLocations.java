package gg.archipelago.aprandomizer.events;

import gg.archipelago.aprandomizer.APRandomizer;
import io.github.archipelagomw.events.ArchipelagoEventListener;
import io.github.archipelagomw.events.CheckedLocationsEvent;

public class CheckedLocations {

    // Fired on RoomUpdate: covers /send_location, release and collect from other slots.
    @ArchipelagoEventListener
    public void onCheckedLocations(CheckedLocationsEvent event) {
        if (event.checkedLocations == null || event.checkedLocations.isEmpty()) return;
        APRandomizer.getLayerManager().clearLayersFromServer(event.checkedLocations);
    }
}
