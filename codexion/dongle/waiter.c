/* ************************************************************************** */
/* ** */
/* ** */
/*   waiter.c */
/* ** */
/*   By: jojo8356 */
/* ** */
/*   Created: 8 Nov by jojo8356 */
/*   Updated: 8 Nov by jojo8356 */
/* ** */
/* ************************************************************************** */
#include "dongle.h"
#include <stdlib.h>

t_waiter	*waiter_create(t_coder *c, t_sim *sim)
{
	t_waiter	*w;
	long long	deadline;

	w = malloc(sizeof(t_waiter));
	if (w == NULL)
		return (NULL);
	w->id = c->id;
	w->coder = c;
	w->seq = 0;
	w->next = NULL;
	pthread_mutex_lock(&c->state_mutex);
	deadline = c->last_compile_start + sim->tb;
	pthread_mutex_unlock(&c->state_mutex);
	if (sim->edf != 0)
		w->priority = deadline;
	else
		w->priority = 0;
	return (w);
}
