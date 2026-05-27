package com.chatworld.app.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import com.chatworld.app.R
import com.chatworld.app.ui.auth.PhoneAuthActivity
import com.chatworld.app.utils.PreferencesManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

data class OnboardingPage(
    val titleRes: Int,
    val subtitleRes: Int,
    val imageRes: Int,
    val bgColor: Int
)

@AndroidEntryPoint
class OnboardingActivity : AppCompatActivity() {

    @Inject lateinit var prefs: PreferencesManager

    private val pages = listOf(
        OnboardingPage(R.string.onboarding_title_1, R.string.onboarding_subtitle_1, R.drawable.ic_onboarding_1, R.color.colorOnboarding1),
        OnboardingPage(R.string.onboarding_title_2, R.string.onboarding_subtitle_2, R.drawable.ic_onboarding_2, R.color.colorOnboarding2),
        OnboardingPage(R.string.onboarding_title_3, R.string.onboarding_subtitle_3, R.drawable.ic_onboarding_3, R.color.colorOnboarding3)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_onboarding)
        val pager = findViewById<ViewPager2>(R.id.viewPager)
        val tabs  = findViewById<TabLayout>(R.id.tabIndicator)
        val btnNext = findViewById<Button>(R.id.btnNext)
        val btnSkip = findViewById<Button>(R.id.btnSkip)

        pager.adapter = OnboardingAdapter(pages)
        TabLayoutMediator(tabs, pager) { _, _ -> }.attach()

        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                val isLast = position == pages.lastIndex
                btnNext.text = if (isLast) getString(R.string.get_started) else getString(R.string.next)
                btnSkip.visibility = if (isLast) View.GONE else View.VISIBLE
            }
        })

        btnNext.setOnClickListener {
            val curr = pager.currentItem
            if (curr < pages.lastIndex) pager.currentItem = curr + 1
            else finish()
        }
        btnSkip.setOnClickListener { finish() }
    }

    override fun finish() {
        prefs.onboardingDone = true
        startActivity(Intent(this, PhoneAuthActivity::class.java))
        super.finish()
    }
}

class OnboardingAdapter(private val pages: List<OnboardingPage>) :
    RecyclerView.Adapter<OnboardingAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val title: TextView = v.findViewById(R.id.tvTitle)
        val subtitle: TextView = v.findViewById(R.id.tvSubtitle)
        val image: ImageView = v.findViewById(R.id.ivIllustration)
        val root: View = v
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.page_onboarding, parent, false)
    )

    override fun getItemCount() = pages.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val p = pages[pos]
        h.title.setText(p.titleRes)
        h.subtitle.setText(p.subtitleRes)
        h.image.setImageResource(p.imageRes)
        h.root.setBackgroundResource(p.bgColor)
    }
}
