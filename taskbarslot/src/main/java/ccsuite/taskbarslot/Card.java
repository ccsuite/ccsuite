package ccsuite.taskbarslot;

import lombok.*;
import lombok.experimental.Accessors;

/** One registered card: its id (the registry subkey), the title of the window to host, its order in the band, and its size in card units (101 x 44 unless it says otherwise). */
@Data @Accessors(fluent = true) @AllArgsConstructor
public class Card {
    String id, title;
    int order, width, height;

    public Card(String id, String title, int order) { this(id, title, order, BandLayout.UNIT_W, BandLayout.UNIT_H); }
}
