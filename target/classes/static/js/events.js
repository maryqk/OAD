document.addEventListener('DOMContentLoaded', () => {
    const form = document.getElementById('filter-form');
    const resetBtn = document.getElementById('reset-btn');
    const container = document.getElementById('events-container');
    const emptyState = document.getElementById('empty-state');
    const countEl = document.getElementById('events-count');


    const descTooltip = document.createElement('div');
    descTooltip.className = 'custom-tooltip desc-tooltip';
    document.body.appendChild(descTooltip);

    const weatherTooltip = document.createElement('div');
    weatherTooltip.className = 'custom-tooltip weather-tooltip';
    document.body.appendChild(weatherTooltip);

    let descTimeout;

    function formatDate(dateString) {
        if (!dateString) return '';
        const parts = dateString.split('-');
        return `${parts[2]}.${parts[1]}.${parts[0]}`;
    }

    function getWeatherText(status) {
        switch (status) {
            case 'GREEN': return 'Чудова погода';
            case 'YELLOW': return 'Можливий дощ';
            case 'RED': return 'Погана погода';
            default: return 'Прогноз відсутній';
        }
    }

    async function fetchEvents() {
        container.innerHTML = '<div style="grid-column: 1/-1; text-align: center; padding: 40px; color: var(--muted);">Завантаження...</div>';

        const formData = new FormData(form);
        const params = new URLSearchParams();

        for (const [key, value] of formData.entries()) {
            if (value) params.append(key, value);
        }

        try {
            const response = await fetch(`/api/events?${params.toString()}`);
            if (!response.ok) throw new Error('Помилка мережі');
            const events = await response.json();

            renderEvents(events);
        } catch (error) {
            console.error('Помилка:', error);
            container.innerHTML = '<div style="grid-column: 1/-1; text-align: center; color: red;">Помилка завантаження даних.</div>';
        }
    }

    function renderEvents(events) {
        countEl.textContent = `${events.length} івентів знайдено`;
        container.innerHTML = '';

        if (events.length === 0) {
            container.style.display = 'none';
            emptyState.style.display = 'flex';
            return;
        }

        container.style.display = 'grid';
        emptyState.style.display = 'none';

        events.forEach(event => {
            const statusName = event.weatherStatus || 'UNKNOWN';
            const badgeText = getWeatherText(statusName);

            const temp = event.tempAvgC !== null ? event.tempAvgC + ' C' : '--';
            const wind = event.windMaxKmh !== null ? event.windMaxKmh + ' км/год' : '--';
            const precip = event.precipProbability !== null ? event.precipProbability + '%' : '--';

            const imageHtml = event.imageUrl
                ? `<img src="${event.imageUrl}" alt="${event.title}" loading="lazy"/>`
                : `<div style="width:100%;height:100%;background:var(--border);display:flex;align-items:center;justify-content:center;color:var(--muted);font-size:14px;">Немає фото</div>`;

            const timeHtml = event.eventTime ? `<span class="dot">-</span> <span>${event.eventTime.substring(0,5)}</span>` : '';
            const cityHtml = event.city ? `<span class="dot">-</span> <span>${event.city}</span>` : '';
            const typeHtml = event.eventType ? `<span style="font-size:12px; color:var(--muted);">${event.eventType}</span>` : '';
            const venueHtml = event.venue || '';
            const priceStyle = event.priceInfo === 'Продано' ? 'color:var(--muted)' : '';
            const priceHtml = event.priceInfo || '';

            const card = document.createElement('div');
            card.className = 'event-card';
            card.innerHTML = `
                <div class="event-card__image">
                    ${imageHtml}
                    <div class="event-card__badge">
                        <span class="badge weather-hover-badge ${event.weatherBadgeClass || ''}" 
                              data-status="${badgeText}" 
                              data-temp="${temp}" 
                              data-wind="${wind}" 
                              data-precip="${precip}">
                            ${badgeText}
                        </span>
                    </div>
                </div>
                <div class="event-card__body">
                    <div class="event-card__meta">
                        <span>${formatDate(event.eventDate)}</span>
                        ${timeHtml}
                        ${cityHtml}
                    </div>
                    <a href="/events/${event.id}" class="event-card__title">${event.title}</a>
                    ${typeHtml}
                </div>
                <div class="event-card__footer" style="display:flex; justify-content:space-between; align-items:center;">
                    <div>
                        <div class="event-card__venue">${venueHtml}</div>
                        <div class="event-card__price" style="${priceStyle}">${priceHtml}</div>
                    </div>
                    <button class="btn btn-outline btn-sm hover-desc-btn" data-id="${event.id}">Деталі</button>
                </div>
            `;
            container.appendChild(card);
        });

        attachTooltips();
    }

    function attachTooltips() {
        const descButtons = document.querySelectorAll('.hover-desc-btn');
        const weatherBadges = document.querySelectorAll('.weather-hover-badge');


        descButtons.forEach(btn => {
            btn.addEventListener('mouseenter', async (e) => {
                const eventId = e.target.getAttribute('data-id');

                descTooltip.innerHTML = 'Завантаження опису...';
                descTooltip.classList.add('active');

                const rect = e.target.getBoundingClientRect();
                descTooltip.style.left = `${rect.left + window.scrollX - 250}px`; // Зсув ліворуч, щоб не виходило за екран
                descTooltip.style.top = `${rect.bottom + window.scrollY + 10}px`;

                try {
                    // Звертаємось до нового ендпоінту
                    const response = await fetch(`/api/events/${eventId}/description`);
                    if (!response.ok) throw new Error('Помилка сервера');

                    const data = await response.json();
                    const descText = data.description
                        ? (data.description.length > 300 ? data.description.substring(0, 300) + '...' : data.description)
                        : 'Опис відсутній на сайті.';

                    descTooltip.innerHTML = `${descText}`;
                } catch (err) {
                    descTooltip.innerHTML = 'Не вдалося завантажити опис.';
                }
            });

            btn.addEventListener('mouseleave', () => {
                descTimeout = setTimeout(() => {
                    descTooltip.classList.remove('active');
                }, 200);
            });
        });

        descTooltip.addEventListener('mouseenter', () => clearTimeout(descTimeout));
        descTooltip.addEventListener('mouseleave', () => descTooltip.classList.remove('active'));


        weatherBadges.forEach(badge => {
            badge.addEventListener('mouseenter', (e) => {
                const b = e.target;
                const status = b.getAttribute('data-status');
                const temp = b.getAttribute('data-temp');
                const wind = b.getAttribute('data-wind');
                const precip = b.getAttribute('data-precip');

                if (status === 'Прогноз відсутній') {
                    weatherTooltip.innerHTML = `<div class="weather-title">Дані недоступні</div><div style="color:var(--muted); font-size:12px;">Прогноз є лише на найближчі дні.</div>`;
                } else {
                    weatherTooltip.innerHTML = `
                        <div class="weather-title">${status}</div>
                        <div class="weather-grid">
                            <span class="wg-label">Температура:</span> <span class="wg-value">${temp}</span>
                            <span class="wg-label">Вітер:</span> <span class="wg-value">${wind}</span>
                            <span class="wg-label">Опади:</span> <span class="wg-value">${precip}</span>
                        </div>
                    `;
                }

                weatherTooltip.classList.add('active');

                const rect = b.getBoundingClientRect();
                weatherTooltip.style.left = `${rect.left + window.scrollX}px`;
                weatherTooltip.style.top = `${rect.bottom + window.scrollY + 10}px`;
            });

            badge.addEventListener('mouseleave', () => {
                weatherTooltip.classList.remove('active');
            });
        });
    }

    form.addEventListener('submit', (e) => {
        e.preventDefault();
        fetchEvents();
        const params = new URLSearchParams(new FormData(form)).toString();
        window.history.pushState({}, '', `${window.location.pathname}?${params}`);
    });

    resetBtn.addEventListener('click', () => {
        form.reset();
        fetchEvents();
        window.history.pushState({}, '', window.location.pathname);
    });

    fetchEvents();
});