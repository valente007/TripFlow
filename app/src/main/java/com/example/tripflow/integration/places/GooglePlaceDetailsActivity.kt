package com.example.tripflow.integration.places

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.FragmentActivity
import com.example.tripflow.R
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.widget.PlaceDetailsFragment
import com.google.android.libraries.places.widget.PlaceLoadListener

internal class GooglePlaceDetailsActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val placeId = intent.getStringExtra(PLACE_ID)
        val key = googleMapsKey()
        if (placeId.isNullOrBlank() || key == null) {
            finish()
            return
        }
        initializePlaces(key)
        val body = FrameLayout(this).apply { id = R.id.nearby_google_details }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                WindowInsetsCompat.CONSUMED
            }
            addView(Button(context).apply {
                setText(R.string.trip_action_close)
                setOnClickListener { finish() }
            })
            addView(body, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        })
        val existing = supportFragmentManager.findFragmentById(body.id) as? PlaceDetailsFragment
        val details = existing ?: PlaceDetailsFragment.newInstance(PlaceDetailsFragment.STANDARD_CONTENT)
        details.setPlaceLoadListener(object : PlaceLoadListener {
            override fun onSuccess(place: Place) = Unit
            override fun onFailure(e: Exception) {
                Toast.makeText(this@GooglePlaceDetailsActivity, R.string.nearby_google_details_failed, Toast.LENGTH_LONG).show()
                finish()
            }
        })
        if (existing == null) {
            supportFragmentManager.beginTransaction().add(body.id, details).commitNow()
            body.post { if (details.isAdded) details.loadWithPlaceId(placeId) }
        }
    }

    companion object {
        private const val PLACE_ID = "place_id"

        fun open(context: Context, placeId: String) {
            context.startActivity(Intent(context, GooglePlaceDetailsActivity::class.java).putExtra(PLACE_ID, placeId))
        }
    }
}
