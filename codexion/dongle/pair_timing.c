/* ************************************************************************** */
/* ** */
/* ** */
/*   pair_timing.c */
/* ** */
/*   By: jojo8356 */
/* ** */
/*   Created: 8 Nov by jojo8356 */
/*   Updated: 8 Nov by jojo8356 */
/* ** */
/* ************************************************************************** */
#include "pair_timing.h"
#include "utils.h"
#include <time.h>

static long long	pair_free_at(t_sim *sim, t_waiter *w)
{
	t_dongle	*d1;
	t_dongle	*d2;

	d1 = sim->dongles[w->coder->left];
	d2 = sim->dongles[w->coder->right];
	if (d1->in_use != 0 || d2->in_use != 0)
		return (0);
	if (d1->released_at > d2->released_at)
		return (d1->released_at);
	return (d2->released_at);
}

static long long	next_pair_ready_at(t_sim *sim, long long now)
{
	t_waiter	*w;
	long long	ready_at;
	long long	earliest;

	earliest = 0;
	w = sim->waiters;
	while (w != NULL)
	{
		ready_at = pair_free_at(sim, w);
		if (ready_at > now && (earliest == 0 || ready_at < earliest))
			earliest = ready_at;
		w = w->next;
	}
	return (earliest);
}

static void	wait_pair_deadline(t_sim *sim, long delay)
{
	struct timespec	wake_at;

	clock_gettime(CLOCK_REALTIME, &wake_at);
	wake_at.tv_sec += (time_t)(delay / 1000);
	wake_at.tv_nsec += (long)(delay % 1000) * 1000000L;
	if (wake_at.tv_nsec >= 1000000000L)
	{
		wake_at.tv_sec++;
		wake_at.tv_nsec -= 1000000000L;
	}
	pthread_cond_timedwait(&sim->queue_cond, &sim->queue_mutex, &wake_at);
}

void	pair_wait_for_change(t_sim *sim)
{
	long long	now;
	long long	earliest;

	now = now_ms();
	earliest = next_pair_ready_at(sim, now);
	if (earliest == 0)
	{
		pthread_cond_wait(&sim->queue_cond, &sim->queue_mutex);
		return ;
	}
	wait_pair_deadline(sim, (long)(earliest - now));
}
