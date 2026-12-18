package com.example.mall.network;

import com.example.mall.model.Result;
import com.google.gson.Gson;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public abstract class ApiCallback<T> implements Callback<Result<T>> {
    public abstract static class Empty extends ApiCallback<Void> {}

    public abstract void success(T data);
    public abstract void failure(String message);

    @Override public void onResponse(Call<Result<T>> call, Response<Result<T>> response) {
        if (call.isCanceled()) return;
        Result<T> result = response.body();
        if (result != null && result.code == 200) {
            if (result.data == null && !(this instanceof Empty)
                    || result.data instanceof java.util.List<?> rows && rows.stream().anyMatch(row ->
                        row == null || row instanceof com.example.mall.model.Product p
                            && (p.name == null || p.category == null || p.price == null))) {
                failure("内容加载异常，请重新加载");
                return;
            }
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
        int status = response.code();
        if (status == 408 || status == 504) failure("响应时间有点长，请稍后重试");
        else if (status >= 500) failure("商城暂时无法提供服务，请稍后重试");
        else if (status == 429) failure("操作太频繁了，请稍等片刻再试");
        else if (status == 401) failure(call.request().url().encodedPath().endsWith("/auth/login")
                ? "用户名或密码不正确，请检查后再试" : "登录已过期，请重新登录");
        else if (message != null && message.length() <= 100 && message.matches(".*[一-鿿].*")
                && !message.contains("<") && !message.contains("Exception")) failure(message);
        else if (status == 404) failure("暂时找不到这项内容，请返回刷新后再试");
        else failure("这次操作没有完成，请稍后重试");
    }

    protected void disconnected(String message) { failure(message); }

    @Override public void onFailure(Call<Result<T>> call, Throwable error) {
        if (call.isCanceled()) return;
        if (error instanceof java.net.SocketTimeoutException) disconnected("连接超时，请检查网络后重试");
        else if (error instanceof javax.net.ssl.SSLException) failure("暂时无法安全连接商城，请稍后再试");
        else if (error instanceof com.google.gson.stream.MalformedJsonException
                || !(error instanceof java.io.IOException)) failure("内容加载异常，请重新加载");
        else disconnected("暂时连不上商城，请检查网络后重试");
    }
}
