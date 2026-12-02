/* ************************************************************************** */
/* ** */
/* ** */
/*   pair_queue.c */
/* ** */
/*   By: jojo8356 */
/* ** */
/*   Created: 8 Nov by jojo8356 */
/*   Updated: 8 Nov by jojo8356 */
/* ** */
/* ************************************************************************** */
#include "pair_queue.h"
#include "heap.h"

void	pair_queue_remove(t_sim *sim, t_waiter *w)
{
	t_waiter	**current;

	current = &sim->waiters;
	while (*current != NULL && *current != w)
		current = &(*current)->next;
	if (*current == w)
		*current = w->next;
	w->next = NULL;
}

void	pair_queue_add(t_sim *sim, t_waiter *w)
{
	t_waiter	**current;

	current = &sim->waiters;
	while (*current != NULL && waiter_less(*current, w))
		current = &(*current)->next;
	w->next = *current;
	*current = w;
}

static int	pair_is_ready(t_dongle *d1, t_dongle *d2, long long now)
{
	if (d1 != d2 && d1->in_use == 0 && d2->in_use == 0
		&& now >= d1->released_at && now >= d2->released_at)
		return (1);
	return (0);
}

t_waiter	*pair_queue_best_ready(t_sim *sim, long long now)
{
	t_waiter	*w;
	t_dongle	*d1;
	t_dongle	*d2;

	sim->queue_epoch++;
	w = sim->waiters;
	while (w != NULL)
	{
		d1 = sim->dongles[w->coder->left];
		d2 = sim->dongles[w->coder->right];
		if (d1->reservation_epoch != sim->queue_epoch
			&& d2->reservation_epoch != sim->queue_epoch)
		{
			if (pair_is_ready(d1, d2, now))
				return (w);
			if (d1->in_use == 0 && now >= d1->released_at)
				d1->reservation_epoch = sim->queue_epoch;
			if (d2->in_use == 0 && now >= d2->released_at)
				d2->reservation_epoch = sim->queue_epoch;
		}
		w = w->next;
	}
	return (NULL);
}
