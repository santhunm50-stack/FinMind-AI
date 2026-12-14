// =====================================
// FINMIND AI SERVICE WORKER
// =====================================

self.addEventListener("install", (event) => {
    self.skipWaiting();
});

self.addEventListener("activate", (event) => {
    event.waitUntil(self.clients.claim());
});

// Receive push notification from backend
self.addEventListener("push", (event) => {

    let data = {
        title: "FinMind AI",
        body: "You have a new financial reminder.",
        url: "/index.html"
    };

    if (event.data) {
        try {
            data = {
                ...data,
                ...event.data.json()
            };
        } catch (error) {
            data.body = event.data.text();
        }
    }

    const options = {
        body: data.body,
        icon: "/icon.png",
        badge: "/icon.png",
        tag: data.tag || "finmind-notification",
        data: {
            url: data.url || "/index.html"
        },
        requireInteraction: true
    };

    event.waitUntil(
        self.registration.showNotification(
            data.title,
            options
        )
    );
});

// Open FinMind when notification is clicked
self.addEventListener("notificationclick", (event) => {

    event.notification.close();

    const targetUrl =
        event.notification.data?.url || "/index.html";

    event.waitUntil(
        clients.matchAll({
            type: "window",
            includeUncontrolled: true
        }).then((clientList) => {

            for (const client of clientList) {
                if ("focus" in client) {
                    client.navigate(targetUrl);
                    return client.focus();
                }
            }

            return clients.openWindow(targetUrl);
        })
    );
});