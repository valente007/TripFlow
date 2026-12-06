package com.example.tripflow.data.local

import com.example.tripflow.data.repository.TripRepository
import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.NearbyPoint
import com.example.tripflow.domain.model.NavigationMode
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripActivity
import com.example.tripflow.domain.model.TripDay
import com.example.tripflow.domain.model.TripInformation
import com.example.tripflow.domain.model.TripLocation

object DemoTripRepository : TripRepository {
    private val trip = Trip(
        id = "demo-weekend",
        name = "Un week-end en balade",
        country = "FR",
        timezone = "Europe/Paris",
        language = "fr",
        demo = true,
        transportModes = listOf("walking"),
        nearbyServices = listOf("Boulangeries", "Restaurants", "Toilettes"),
        nearbyPoints = listOf(
            NearbyPoint("Boulangeries", TripLocation("Boulangerie de démonstration", latitude = 49.701, longitude = 0.201)),
            NearbyPoint("Restaurants", TripLocation("Restaurant de démonstration", latitude = 49.705, longitude = 0.205)),
        ),
        days = listOf(
            TripDay(
                id = "demo-day",
                date = "2027-06-01",
                title = "Une journée à pied",
                activities = listOf(
                    TripActivity(
                        id = "demo-breakfast",
                        title = "Petit-déjeuner",
                        description = "Prendre le temps de préparer la journée.",
                        startTime = "08:30",
                        actions = emptyList(),
                    ),
                    TripActivity(
                        id = "demo-walk",
                        title = "Balade au bord de l’eau",
                        description = "Suivre la promenade jusqu’au jardin.",
                        startTime = "10:00",
                        endTime = "11:30",
                        location = TripLocation(name = "Départ de la promenade", latitude = 49.7, longitude = 0.2),
                        actions = listOf(
                            TripAction(
                                type = ActionType.NAVIGATION,
                                label = "Voir l’itinéraire à pied",
                                mode = NavigationMode.WALKING,
                                primary = true,
                            ),
                        ),
                    ),
                    TripActivity(
                        id = "demo-lunch",
                        title = "Pause déjeuner",
                        description = "Choisir un endroit selon l’envie du moment.",
                        optional = true,
                        actions = listOf(
                            TripAction(
                                type = ActionType.NEARBY_SEARCH,
                                label = "Chercher un restaurant",
                                category = "Restaurants",
                            ),
                        ),
                    ),
                ),
            ),
            TripDay(
                id = "demo-day-2",
                date = "2027-06-02",
                title = "Une matinée tranquille",
                activities = listOf(
                    TripActivity(
                        id = "demo-workshop",
                        title = "Visite guidée",
                        description = "Rendez-vous à l’entrée du jardin.",
                        startTime = "10:00",
                        fixed = true,
                        actions = emptyList(),
                    ),
                    TripActivity(
                        id = "demo-market",
                        title = "Passage au marché",
                        actions = emptyList(),
                    ),
                ),
            ),
        ),
        information = listOf(
            TripInformation(
                title = "Carnet de voyage",
                text = "Ce programme est fictif. Il ne contient aucune réservation.",
                actions = emptyList(),
            ),
        ),
    )

    override fun getActiveTrip(): Trip = trip
}
