package com.example.mall.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;
import androidx.activity.result.contract.ActivityResultContracts;
import com.example.mall.R;
import com.example.mall.databinding.ActivityAuthBinding;
import com.example.mall.model.Credentials;
import com.example.mall.model.LoginResponse;
import com.example.mall.network.ApiCallback;
import com.example.mall.ui.base.Screen;
import com.example.mall.ui.main.MainActivity;
import java.nio.charset.StandardCharsets;
import retrofit2.Call;
import static com.example.mall.network.RetrofitClient.*;

abstract class AuthActivity extends Screen {
    private ActivityAuthBinding binding;
    private Call<?> request;
    abstract boolean registering();

    private final androidx.activity.result.ActivityResultLauncher<Intent> register =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    binding.username.setText(result.getData().getStringExtra("username"));
                    binding.password.setText("");
                    binding.password.requestFocus();
                    binding.error.setVisibility(View.GONE);
                    Toast.makeText(this, "注册成功，请登录", Toast.LENGTH_SHORT).show();
                }
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!session.token().isEmpty()) {
            enter();
            return;
        }
        binding = ActivityAuthBinding.inflate(getLayoutInflater());
        content(binding.getRoot());
        binding.title.setText(registering() ? R.string.register_title : R.string.login_title);
        binding.confirmBox.setVisibility(registering() ? View.VISIBLE : View.GONE);
        binding.switchMode.setText(registering() ? R.string.signin : R.string.signup);
        binding.switchMode.setOnClickListener(v -> {
            if (registering()) finish();
            else register.launch(new Intent(this, RegisterActivity.class));
        });
        busy(false);
        binding.submit.setOnClickListener(v -> submit());
        var last = registering() ? binding.confirm : binding.password;
        last.setImeOptions(EditorInfo.IME_ACTION_DONE);
        last.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            submit();
            return true;
        });
    }

    private void enter() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    private void busy(boolean active) {
        binding.submit.setEnabled(!active);
        binding.switchMode.setEnabled(!active);
        binding.submit.setText(active ? "请稍候…" : getString(registering() ? R.string.register : R.string.login));
    }

    private void error(String message) {
        busy(false);
        binding.error.setVisibility(View.VISIBLE);
        binding.error.setText(message);
    }

    private void submit() {
        if (!binding.submit.isEnabled()) return;
        String name = binding.username.getText().toString().trim();
        String password = binding.password.getText().toString();
        if (name.isEmpty() || name.length() > 40) {
            error("用户名应为 1 至 40 个字符");
            return;
        }
        if (password.trim().isEmpty() || password.length() < 6 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            error("密码至少 6 位，且不超过 72 字节");
            return;
        }
        if (registering() && !password.contentEquals(binding.confirm.getText())) {
            error("两次输入的密码不一致");
            return;
        }
        binding.error.setVisibility(View.GONE);
        busy(true);
        Credentials input = new Credentials(name, password);
        if (registering()) {
            var call = API.register(input);
            request = call;
            call.enqueue(new ApiCallback<>() {
                @Override public void success(Long id) {
                    setResult(RESULT_OK, new Intent().putExtra("username", name));
                    finish();
                }
                @Override public void failure(String message) { error(message); }
            });
        } else {
            var call = API.login(input);
            request = call;
            call.enqueue(new ApiCallback<>() {
                @Override public void success(LoginResponse login) {
                    session.save(login);
                    enter();
                }
                @Override public void failure(String message) { error(message); }
            });
        }
    }

    @Override protected void onDestroy() {
        if (request != null) request.cancel();
        super.onDestroy();
    }
}
