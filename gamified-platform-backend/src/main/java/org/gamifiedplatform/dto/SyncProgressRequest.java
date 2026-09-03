package org.gamifiedplatform.dto;

import lombok.*;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SyncProgressRequest {
    private List<SyncProgressItemDto> items;
}
