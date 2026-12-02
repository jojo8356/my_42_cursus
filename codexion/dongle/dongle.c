/* ************************************************************************** */
/* ** */
/* ** */
/*   dongle.c */
/* ** */
/*   By: jojo8356 */
/* ** */
/*   Created: 8 Nov by jojo8356 */
/*   Updated: 8 Nov by jojo8356 */
/* ** */
/* ************************************************************************** */
/* ** dongle.c - single-dongle lifecycle and heap operations ** */
#include "dongle.h"
#include "heap.h"
#include "monitor.h"
#include "utils.h"
#include <stdlib.h>

void	dongle_init(t_dongle *d, int cap)
{
	d->in_use = 0;
	d->reservation_epoch = 0;
	d->released_at = 0;
	d->heap_cap = cap;
	d->heap_size = 0;
	d->seq = 0;
	d->heap = malloc(sizeof(t_waiter *) * (size_t)cap);
	pthread_mutex_init(&d->mutex, NULL);
	pthread_cond_init(&d->cond, NULL);
}

void	heap_remove(t_dongle *d, t_waiter *w)
{
	int	i;
	int	last;

	i = 0;
	while (i < d->heap_size && d->heap[i] != w)
		i++;
	if (i == d->heap_size)
		return ;
	last = d->heap_size - 1;
	d->heap_size = last;
	if (i == last)
		return ;
	d->heap[i] = d->heap[last];
	if (i > 0 && waiter_less(d->heap[i], d->heap[(i - 1) / 2]))
		heap_sift_up(d, i);
	else
		heap_sift_down(d, i);
}

static t_waiter	*wait_on_dongle(t_dongle *d, t_waiter *w, t_sim *sim)
{
	int	free_now;

	while (1)
	{
		if (stop_is_set(sim) != 0)
		{
			heap_remove(d, w);
			pthread_mutex_unlock(&d->mutex);
			free(w);
			return (NULL);
		}
		free_now = (d->in_use == 0 && now_ms() >= d->released_at);
		if (d->heap_size > 0 && d->heap[0] == w && free_now)
		{
			heap_pop(d);
			d->in_use = 1;
			pthread_mutex_unlock(&d->mutex);
			return (w);
		}
		pthread_cond_wait(&d->cond, &d->mutex);
	}
}

t_waiter	*dongle_acquire(t_dongle *d, t_coder *c, t_sim *sim)
{
	t_waiter	*w;

	pthread_mutex_lock(&d->mutex);
	w = waiter_create(c, sim);
	if (w == NULL)
	{
		pthread_mutex_unlock(&d->mutex);
		set_stop(sim);
		return (NULL);
	}
	d->seq++;
	w->seq = d->seq;
	if (sim->edf == 0)
		w->priority = w->seq;
	heap_push(d, w);
	return (wait_on_dongle(d, w, sim));
}

void	dongle_release(t_dongle *d, t_waiter *w, t_sim *sim)
{
	pthread_mutex_lock(&d->mutex);
	d->in_use = 0;
	d->released_at = now_ms() + sim->cd;
	pthread_cond_broadcast(&d->cond);
	pthread_mutex_unlock(&d->mutex);
	free(w);
}
