package com.homeservice.dto;

public class HealthResponse {

    private String status;
    private String time;

    public HealthResponse() {
    }

    public HealthResponse(String status, String time) {
        this.status = status;
        this.time = time;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getTime() {
        return time;
    }

    public void setTime(String time) {
        this.time = time;
    }
}
