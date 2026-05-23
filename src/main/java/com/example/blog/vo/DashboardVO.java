package com.example.blog.vo;

import lombok.Data;

@Data
public class DashboardVO {

    private Long articleCount;
    private Long commentCount;
    private Long userCount;
    private Long todayViewCount;
    private Long totalViewCount;
}
