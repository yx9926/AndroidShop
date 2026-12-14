package com.example.mall.network;

import com.example.mall.model.Result;
import com.google.gson.Gson;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public abstract class ApiCallback<T> implements Callback<Result<T>> {
    public abstract void success(T data);
    public abstract void failure(String message);

    @Override public void onResponse(Call<Result<T>> call, Response<Result<T>> response) {
        if (call.isCanceled()) return;
        Result<T> result = response.body();
        if (result != null && result.code == 200) {
            success(result.data);
            return;
        }
        String message = result == null ? null : result.message;
        if (response.errorBody() != null) {
            try (var error = response.errorBody()) {
                message = new Gson().fromJson(error.string(), Result.class).message;
            } catch (Exception ignored) {
                // 非 JSON 错误页使用统一提示。
            }
        }
        failure(message == null ? "请求失败，请稍后再试" : message);
    }

    public void disconnected() { failure("网络连接失败，请检查网络或服务地址"); }

    @Override public void onFailure(Call<Result<T>> call, Throwable error) {
        if (!call.isCanceled()) disconnected();
    }
}
