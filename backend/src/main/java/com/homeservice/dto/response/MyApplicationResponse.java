package com.homeservice.dto.response;

import java.util.List;

/** 我的入驻申请：最新一条 + 历史列表。 */
public record MyApplicationResponse(StaffApplicationResponse latest, List<StaffApplicationResponse> history) {
}
