/* ************************************************************************** */
/* ** */
/* ** */
/*   pair_acquire.c */
/* ** */
/*   By: jojo8356 */
/* ** */
/*   Created: 8 Nov by jojo8356 */
/*   Updated: 8 Nov by jojo8356 */
/* ** */
/* ************************************************************************** */
#include "dongle.h"
#include "monitor.h"
#include "pair_queue.h"
#include "pair_timing.h"
#include "utils.h"
#include <stdlib.h>

static t_waiter	*wait_for_pair(t_waiter *w, t_dongle *d1,
		t_dongle *d2, t_sim *sim)
{
	while (1)
	{
		if (stop_is_set(sim) != 0)
		{
			pair_queue_remove(sim, w);
			pthread_mutex_unlock(&sim->queue_mutex);
			free(w);
			return (NULL);
		}
		if (pair_queue_best_ready(sim, now_ms()) == w)
		{
			pair_queue_remove(sim, w);
			d1->in_use = 1;
			d2->in_use = 1;
			pthread_cond_broadcast(&sim->queue_cond);
			pthread_mutex_unlock(&sim->queue_mutex);
			return (w);
		}
		pair_wait_for_change(sim);
	}
}

t_waiter	*dongle_acquire_pair(t_dongle *d1, t_dongle *d2,
		t_coder *c, t_sim *sim)
{
	t_waiter	*w;

	if (d1 == d2)
		return (NULL);
	w = waiter_create(c, sim);
	if (w == NULL)
	{
		set_stop(sim);
		return (NULL);
	}
	pthread_mutex_lock(&sim->queue_mutex);
	sim->waiter_seq++;
	w->seq = sim->waiter_seq;
	if (sim->edf == 0)
		w->priority = w->seq;
	pair_queue_add(sim, w);
	return (wait_for_pair(w, d1, d2, sim));
}

void	dongle_release_pair(t_dongle *d1, t_dongle *d2,
		t_waiter *w, t_sim *sim)
{
	long long	released_at;

	pthread_mutex_lock(&sim->queue_mutex);
	released_at = now_ms() + sim->cd;
	d1->in_use = 0;
	d2->in_use = 0;
	d1->released_at = released_at;
	d2->released_at = released_at;
	pthread_cond_broadcast(&sim->queue_cond);
	pthread_mutex_unlock(&sim->queue_mutex);
	free(w);
}
