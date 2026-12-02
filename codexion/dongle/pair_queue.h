/* ************************************************************************** */
/* ** */
/* ** */
/*   pair_queue.h */
/* ** */
/*   By: jojo8356 */
/* ** */
/*   Created: 8 Nov by jojo8356 */
/*   Updated: 8 Nov by jojo8356 */
/* ** */
/* ************************************************************************** */
#ifndef PAIR_QUEUE_H
# define PAIR_QUEUE_H

# include "codexion.h"

void		pair_queue_remove(t_sim *sim, t_waiter *w);
void		pair_queue_add(t_sim *sim, t_waiter *w);
t_waiter	*pair_queue_best_ready(t_sim *sim, long long now);

#endif
