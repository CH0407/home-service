package com.homeservice.dto.response;

/** 服务人员查看自己的认证档案与当前排名得分。 */
public record MyRankingResponse(
        StaffProfileResponse profile,
        StaffScoreResponse score
) {
}
