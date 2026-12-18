package com.example.mall.ui.profile;

import com.example.mall.ui.shared.ScrollFade;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.fragment.app.Fragment;
import com.example.mall.R;
import com.example.mall.ui.shared.Interests;
import com.example.mall.ui.catalog.SearchActivity;
import com.example.mall.databinding.FragmentProfileBinding;
import com.example.mall.ui.main.MainActivity;
import com.example.mall.ui.order.OrderListActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import static com.example.mall.network.RetrofitClient.session;

public class ProfileFragment extends Fragment {
    public ProfileFragment() { super(R.layout.fragment_profile); }

    @Override public void onViewCreated(View view, Bundle state) {
        var binding = FragmentProfileBinding.bind(view);
        binding.getRoot().setOnScrollChangeListener((v, x, y, oldX, oldY) ->
                ScrollFade.header(binding.profileHeader, y));
        ((MainActivity) requireActivity()).reserveNavigationSpace(this, binding.getRoot().getChildAt(0));
        ((View) binding.visits.getParent()).setOnClickListener(v -> open(Interests.VISITS));
        ((View) binding.favoriteCount.getParent()).setOnClickListener(v -> open(Interests.FAVORITES));
        ((View) binding.couponCount.getParent()).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), MemberActivity.class).putExtra("wallet", true)));
        binding.messages.setOnClickListener(v -> startActivity(new Intent(requireContext(), MemberActivity.class)));
        binding.username.setText(session.username());
        binding.account.setText(getString(R.string.account_id, session.userId()));
        binding.orders.setOnClickListener(v -> startActivity(new Intent(requireContext(), OrderListActivity.class)));
        binding.shipping.setOnClickListener(v -> startActivity(new Intent(requireContext(), AddressActivity.class)));
        binding.settings.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings)
                .setItems(new String[]{getString(R.string.logout)}, (dialog, which) -> ((MainActivity) requireActivity()).logout())
                .show());
        for (android.widget.TextView button : new android.widget.TextView[]{
                binding.pay, binding.send, binding.receive, binding.finishOrder, binding.done}) {
            button.setOnClickListener(v -> startActivity(new Intent(requireContext(), OrderListActivity.class)
                    .putExtra("status", button.getText().toString())));
        }
        binding.service.setOnClickListener(v -> info("客服帮助", "打开“全部订单”选择订单。待付款时可取消，付款后可在订单详情申请退款。审核结果会发到消息中心。"));
        binding.about.setOnClickListener(v -> info("关于商城", "商城  " + com.example.mall.BuildConfig.VERSION_NAME));
    }

    private void open(String kind) {
        startActivity(new Intent(requireContext(), SearchActivity.class).putExtra("kind", kind));
    }

    @Override public void onResume() {
        super.onResume();
        var binding = FragmentProfileBinding.bind(requireView());
        cancelCounts();
        var coupons = com.example.mall.network.RetrofitClient.API.coupons();
        couponRequest = coupons;
        coupons.enqueue(new com.example.mall.network.ApiCallback<>() {
            @Override public void success(java.util.List<com.example.mall.model.Coupon> data) {
                binding.couponCount.setText(String.valueOf(data.stream().filter(c -> "可用".equals(c.state)).count()));
            }
            @Override public void failure(String error) { binding.couponCount.setText("—"); }
        });
        var notices = com.example.mall.network.RetrofitClient.API.messages();
        noticeRequest = notices;
        notices.enqueue(new com.example.mall.network.ApiCallback<>() {
            @Override public void success(java.util.List<com.example.mall.model.Notice> data) {
                long count = data.stream().filter(n -> !n.seen).count();
                binding.messages.setText(count == 0 ? "消息中心" : "消息中心  ·  " + count + " 条未读");
            }
            @Override public void failure(String error) { binding.messages.setText("消息中心  ·  点此查看"); }
        });
        Interests user = new Interests(requireContext());
        binding.visits.setText(String.valueOf(user.list(Interests.VISITS).size()));
        binding.favoriteCount.setText(String.valueOf(user.list(Interests.FAVORITES).size()));
        if (suggestions != null) suggestions.cancel();
        suggestions = com.example.mall.ui.shared.Suggestions.profile(binding.suggestionTitle, binding.suggestions, binding.profileEnd);
    }

    private retrofit2.Call<?> suggestions, couponRequest, noticeRequest;

    private void cancelCounts() {
        if (couponRequest != null) couponRequest.cancel();
        if (noticeRequest != null) noticeRequest.cancel();
    }

    private void info(String title, String message) {
        new MaterialAlertDialogBuilder(requireContext()).setTitle(title).setMessage(message)
                .setPositiveButton("知道了", null).show();
    }

    @Override public void onDestroyView() {
        cancelCounts();
        if (suggestions != null) suggestions.cancel();
        super.onDestroyView();
    }
}
