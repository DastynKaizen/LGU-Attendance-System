package com.lgu.attendancesystem.network;

import com.google.gson.annotations.SerializedName;

public class ImgBBResponse {
    @SerializedName("data")
    private Data data;

    @SerializedName("success")
    private boolean success;

    public Data getData() { return data; }
    public boolean isSuccess() { return success; }

    public static class Data {
        @SerializedName("url")
        private String url;

        public String getUrl() { return url; }
    }
}