package com.example.mall.ui.profile;

import android.os.Bundle;
import android.widget.Toast;
import com.example.mall.databinding.*;
import com.example.mall.model.CheckoutRequest;
import com.example.mall.ui.base.ShoppingScreen;
import com.example.mall.ui.shared.AddressForm;

public class AddressActivity extends ShoppingScreen {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        var ui = ActivityAddressBinding.inflate(getLayoutInflater());
        content(ui.getRoot());
        ui.toolbar.setNavigationOnClickListener(v -> finish());
        if (state == null) AddressForm.fill(ui.shipping, false);
        ui.save.setOnClickListener(v -> {
            CheckoutRequest data = new CheckoutRequest();
            if (!AddressForm.read(ui.shipping, data)) return;
            AddressForm.save(this, data);
            Toast.makeText(this, "默认地址已保存", Toast.LENGTH_SHORT).show();
            finish();
        });
    }
}
