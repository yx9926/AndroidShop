package com.example.mall.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.fragment.app.Fragment;
import com.example.mall.R;
import com.example.mall.databinding.FragmentProfileBinding;
import com.example.mall.ui.main.MainActivity;
import com.example.mall.ui.order.OrderListActivity;
import static com.example.mall.network.RetrofitClient.session;

public class ProfileFragment extends Fragment {
    public ProfileFragment() { super(R.layout.fragment_profile); }

    @Override public void onViewCreated(View view, Bundle state) {
        var binding = FragmentProfileBinding.bind(view);
        binding.username.setText(session.username());
        binding.account.setText(getString(R.string.account_id, session.userId()));
        binding.orders.setOnClickListener(v -> startActivity(new Intent(requireContext(), OrderListActivity.class)));
        binding.shipping.setOnClickListener(v -> startActivity(new Intent(requireContext(), AddressActivity.class)));
        binding.logout.setOnClickListener(v -> ((MainActivity) requireActivity()).logout());
    }
}
