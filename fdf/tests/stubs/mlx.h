/*
** mlx.h — Minimal MiniLibX declarations for headless FdF tests.
**
** The test runner links test_mlx_stub.c instead of the real MiniLibX, so the
** suite can compile without an installed or linked mlx/X11 dependency.
*/
#ifndef FDF_TEST_MLX_H
# define FDF_TEST_MLX_H

void    *mlx_init(void);
void    *mlx_new_window(void *mlx_ptr, int size_x, int size_y, char *title);
int     mlx_clear_window(void *mlx_ptr, void *win_ptr);
void    *mlx_new_image(void *mlx_ptr, int width, int height);
char    *mlx_get_data_addr(void *img_ptr, int *bits_per_pixel,
                            int *line_size, int *endian);
int     mlx_put_image_to_window(void *mlx_ptr, void *win_ptr, void *img_ptr,
                                int pos_x, int pos_y);
int     mlx_string_put(void *mlx_ptr, void *win_ptr, int x, int y,
                       int color, char *str);
int     mlx_loop_hook(void *mlx_ptr, int (*funct_ptr)(), void *param);
int     mlx_loop(void *mlx_ptr);
int     mlx_loop_end(void *mlx_ptr);
int     mlx_destroy_window(void *mlx_ptr, void *win_ptr);
int     mlx_destroy_image(void *mlx_ptr, void *img_ptr);
int     mlx_destroy_display(void *mlx_ptr);
int     mlx_hook(void *win_ptr, int x_event, int x_mask,
                 int (*funct_ptr)(), void *param);

#endif
