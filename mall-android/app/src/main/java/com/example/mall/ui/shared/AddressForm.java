package com.example.mall.ui.shared;

import android.content.Context;
import android.content.SharedPreferences;
import com.example.mall.R;
import com.example.mall.databinding.FormAddressBinding;
import com.example.mall.model.CheckoutRequest;
import com.example.mall.network.ApiConfig;
import static com.example.mall.network.RetrofitClient.session;

public final class AddressForm {
    private static SharedPreferences addresses(Context context) {
        return context.getSharedPreferences("shipping", Context.MODE_PRIVATE);
    }

    private static String key() {
        return ApiConfig.BASE_URL + "#" + session.userId() + "#" + session.username() + "#";
    }

    public static void fill(FormAddressBinding form, boolean example) {
        var prefs = addresses(form.getRoot().getContext());
        String prefix = key();
        boolean sample = example && !prefs.contains(prefix + "receiver");
        form.receiver.setText(prefs.getString(prefix + "receiver", sample ? "张三" : ""));
        form.phone.setText(prefs.getString(prefix + "phone", sample ? "13800000000" : ""));
        form.address.setText(prefs.getString(prefix + "address", sample ? "校园服务站" : ""));
        if (sample) form.hint.setText(R.string.address_sample);
        else if (example) form.hint.setText("本次修改仅用于当前订单");
    }

    public static boolean read(FormAddressBinding form, CheckoutRequest data) {
        data.receiver = form.receiver.getText().toString().trim();
        data.phone = form.phone.getText().toString().trim();
        data.address = form.address.getText().toString().trim();
        if (data.receiver.isEmpty()) {
            form.receiver.setError("请填写收货人");
            form.receiver.requestFocus();
        } else if (!data.phone.matches("[+]?[0-9][0-9 -]{5,22}[0-9]")) {
            form.phone.setError("请填写正确的联系电话");
            form.phone.requestFocus();
        } else if (data.address.isEmpty()) {
            form.address.setError("请填写收货地址");
            form.address.requestFocus();
        } else return true;
        return false;
    }

    public static void save(Context context, CheckoutRequest data) {
        String prefix = key();
        addresses(context).edit().putString(prefix + "receiver", data.receiver)
                .putString(prefix + "phone", data.phone).putString(prefix + "address", data.address).apply();
    }
}
