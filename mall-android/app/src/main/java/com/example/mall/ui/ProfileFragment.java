package com.example.mall.ui;

import android.os.Bundle;
import android.view.View;
import androidx.fragment.app.Fragment;
import com.example.mall.R;
import com.example.mall.databinding.FragmentProfileBinding;
import static com.example.mall.network.RetrofitClient.session;

public class ProfileFragment extends Fragment {
    public ProfileFragment() { super(R.layout.fragment_profile); }

    @Override public void onViewCreated(View view, Bundle state) {
        var binding = FragmentProfileBinding.bind(view);
        binding.username.setText(session.username());
        binding.account.setText(getString(R.string.account_id, session.userId()));
        binding.logout.setOnClickListener(v -> ((MainActivity) requireActivity()).logout());
    }
}
