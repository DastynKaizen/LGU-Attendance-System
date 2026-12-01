package com.lgu.attendancesystem.network;

import retrofit2.Call;
import retrofit2.http.Field;
import retrofit2.http.FormUrlEncoded;
import retrofit2.http.POST;

public interface ImgBBApi {
    @FormUrlEncoded
    @POST("1/upload")
    Call<ImgBBResponse> uploadImage(
            @Field("key") String apiKey,
            @Field("image") String base64Image
    );
}