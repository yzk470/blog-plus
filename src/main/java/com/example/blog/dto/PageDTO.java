package com.example.blog.dto;

import lombok.Data;

@Data
public class PageDTO {

    private long page = 1;
    private long size = 10;
    private String sort;
    private String order;
}
