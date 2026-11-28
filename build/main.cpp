#include <iostream>
#include <string>

int main() {
    int nova_v_a = 10;
    int nova_v_b = 20;
    int nova_v_result = (nova_v_a + nova_v_b);
    if ((nova_v_result > 20)) {
        std::cout << std::string("Result: ", 8) << nova_v_result << std::string("\012", 1);
    }
    for (int nova_v_i = 1; (nova_v_i <= 3); nova_v_i = (nova_v_i + 1)) {
        std::cout << nova_v_i << std::string("\012", 1);
    }
    return 0;
}
