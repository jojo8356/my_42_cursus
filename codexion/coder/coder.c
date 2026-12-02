/* ************************************************************************** */
/* ** */
/* ** */
/*   coder.c */
/* ** */
/*   By: jojo8356 */
/* ** */
/*   Created: 8 Nov by jojo8356 */
/*   Updated: 8 Nov by jojo8356 */
/* ** */
/* ************************************************************************** */
/* ** coder.c - coder lifecycle: acquire, compile, debug, refactor ** */
#include "coder.h"
#include "utils.h"
#include "log.h"
#include "dongle.h"

static void	coder_compile(t_coder *c, t_sim *sim)
{
	pthread_mutex_lock(&c->state_mutex);
	c->compile_count++;
	c->last_compile_start = rel_now_ms(sim);
	pthread_mutex_unlock(&c->state_mutex);
	log_event(sim, c->id, "is compiling");
	sim_sleep(sim, sim->tc);
}

static int	coder_compile_single(t_coder *c, t_sim *sim, t_dongle *d)
{
	t_waiter	*w1;
	t_waiter	*w2;

	w1 = dongle_acquire(d, c, sim);
	if (w1 == NULL)
		return (-1);
	log_event(sim, c->id, "has taken a dongle");
	w2 = dongle_acquire(d, c, sim);
	if (w2 == NULL)
	{
		dongle_release(d, w1, sim);
		return (-1);
	}
	log_event(sim, c->id, "has taken a dongle");
	coder_compile(c, sim);
	dongle_release(d, w1, sim);
	dongle_release(d, w2, sim);
	return (0);
}

static int	coder_compile_pair(t_coder *c, t_sim *sim,
		t_dongle *d1, t_dongle *d2)
{
	t_waiter	*w;

	w = dongle_acquire_pair(d1, d2, c, sim);
	if (w == NULL)
		return (-1);
	log_event(sim, c->id, "has taken a dongle");
	log_event(sim, c->id, "has taken a dongle");
	coder_compile(c, sim);
	dongle_release_pair(d1, d2, w, sim);
	return (0);
}

static int	coder_iterate(t_coder *c, t_sim *sim, t_dongle *d1, t_dongle *d2)
{
	if (stop_is_set(sim) != 0)
		return (-1);
	if (d1 == d2 && coder_compile_single(c, sim, d1) < 0)
		return (-1);
	if (d1 != d2 && coder_compile_pair(c, sim, d1, d2) < 0)
		return (-1);
	if (stop_is_set(sim) != 0)
		return (-1);
	log_event(sim, c->id, "is debugging");
	sim_sleep(sim, sim->td);
	if (stop_is_set(sim) != 0)
		return (-1);
	log_event(sim, c->id, "is refactoring");
	sim_sleep(sim, sim->tr);
	return (0);
}

void	*coder_routine(void *arg)
{
	t_coder		*c;
	t_sim		*sim;
	t_dongle	*d_first;
	t_dongle	*d_second;

	c = (t_coder *)arg;
	sim = c->sim;
	if (c->left < c->right)
	{
		d_first = sim->dongles[c->left];
		d_second = sim->dongles[c->right];
	}
	else
	{
		d_first = sim->dongles[c->right];
		d_second = sim->dongles[c->left];
	}
	while (1)
	{
		if (coder_iterate(c, sim, d_first, d_second) < 0)
			break ;
		if (c->compile_count >= sim->n_compiles)
			break ;
	}
	return (NULL);
}
